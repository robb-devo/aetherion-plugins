package de.aetherion.core.api;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The Manager's book page for any chest menu, built in its title from the pack font {@code aetherion:kit}
 * ({@code AetherionItems/tools/gen_gui_kit.py}; referenced from {@code minecraft:default}, so plain legacy titles
 * reach it): the menu frame in a theme's accent, the parchment, a ledger pocket, seal or small seal under the slots
 * that hold something, and the title plate with the menu's name in the plate's caps.
 *
 * <p>{@link #open} reads the marks off the inventory as it is: glass fillers (any stained pane with a blank name)
 * turn invisible and leave bare parchment, navigation buttons get their pack icons ({@link #BACK} and friends) and
 * sit on small seals, a handful of other items on seals, a list of them in pockets. Menus that need something
 * else (lights made of glass, a fixed layout) pass their own marks.
 *
 * <p>Titles are display-only: route by {@code InventoryHolder}, never by title text.
 */
public final class ChromePage {

    /** Accents; order = {@code THEMES} in gen_gui_kit.py. */
    public enum Theme {
        AETHER, PETS, CASINO, ROULETTE, GUILD, ISLAND, TRADE, DUNGEON, QUEST, FARM, FISH, FORAGE, MINE, FORGE, BETA,
        STORAGE
    }

    /** What sits under a slot. */
    public enum Mark { POCKET, SEAL, BUTTON }

    /** Pack icons (CustomModelData, tools/gen_gui_icons.py): the spacer, on every stained glass pane. */
    public static final int SPACER = 7700;
    /** On {@link Material#BARRIER}. */
    public static final int CLOSE = 7720;
    /** On {@link Material#ARROW}: the round back hook, the page chevrons. */
    public static final int BACK = 7724;
    public static final int PREV = 7725;
    public static final int NEXT = 7726;
    /** On {@link Material#GRAY_STAINED_GLASS_PANE}: dimmed page chevrons. */
    public static final int PREV_OFF = 7727;
    public static final int NEXT_OFF = 7728;

    private static final Set<Integer> NAV = Set.of(CLOSE, BACK, PREV, NEXT, PREV_OFF, NEXT_OFF);
    /** More single items than this on one page read as a list: pockets instead of seals. */
    private static final int MAX_SEALS = 12;

    private static final int FRAME = 0xE100;
    private static final int PAGE = 0xE180;
    private static final int MARK = 0xE200;
    private static final int PLATE = 0xE300;
    private static final int LETTER = 0xE500;
    private static final int SEAL_GLYPH = 16;
    private static final int BUTTON_GLYPH = 17;
    /** The call ring (gen_journal_art.call_ring): 28x28 round one slot, + row, drawn after the marks. */
    private static final int CALL = 0xE4C0;
    private static final int CALL_ADVANCE = 29;
    private static final org.bukkit.NamespacedKey CALL_KEY = java.util.Objects.requireNonNull(
            org.bukkit.NamespacedKey.fromString("aetherion:call"));
    /** Frame and page glyphs measure 256 (pinned last column): advance 257. Marks measure 20. */
    private static final org.bukkit.NamespacedKey BACK_KEY = java.util.Objects.requireNonNull(
            org.bukkit.NamespacedKey.fromString("aetherion:back_from"));

    private static final int PAGE_ADVANCE = 257;
    private static final int MARK_ADVANCE = 21;
    /** Plate end widths per wing level (none, short, long, full) and the fills, as the generator prints them. */
    private static final int[] LEFT_W = {25, 30, 37, 46};
    private static final int[] RIGHT_W = {23, 28, 35, 44};
    private static final int[] REACH = {6, 11, 18, 27};
    private static final int[] FILLS = {1, 2, 4, 8, 16, 32, 64};
    /** Label start from the plate's left border; plate width = label + 36; wings stay inside GUI x 8..167. */
    private static final int LABEL_DX = 19;
    private static final int PLATE_EXTRA = 36;
    static final int MAX_LABEL = 124;
    private static final String LETTERS = "!#%&'()*+,-./0123456789:?ABCDEFGHIJKLMNOPQRSTUVWXYZ·";
    private static final String LETTER_WIDTHS = "1555122552315535555555515555555553555555555555555553";
    private static final int SPACE_W = 3;

    private ChromePage() {
    }

    // ------------------------------------------------------------------------------------------------ opening

    /** Opens {@code inventory} as a book page, marks read off its contents, the plate named after its title. */
    public static InventoryView open(Player player, Inventory inventory, Theme theme) {
        return open(player, inventory, theme, null, null);
    }

    /** Opens {@code inventory} as a book page, marks read off its contents. */
    public static InventoryView open(Player player, Inventory inventory, Theme theme, String label) {
        return open(player, inventory, theme, label, null);
    }

    /** Opens {@code inventory} as a book page with these marks ({@code null}: read off its contents). */
    public static InventoryView open(Player player, Inventory inventory, Theme theme, String label,
                                     Map<Integer, Mark> marks) {
        return open(player, inventory, theme, label, marks, true);
    }

    /**
     * Opens {@code inventory} as a book page; {@code hideFillers} false keeps neutral glass as it is (a menu whose
     * panes are lights or other art of its own).
     */
    public static InventoryView open(Player player, Inventory inventory, Theme theme, String label,
                                     Map<Integer, Mark> marks, boolean hideFillers) {
        if (inventory == null) {
            return null;
        }
        Map<Integer, Mark> page = marks == null ? marks(inventory) : marks;
        // the book has no Close buttons (Esc closes it): a plain one turns into an unseen spacer, its click stays.
        // After the marks are read: the spacer must not make the page look laid out with fillers.
        java.util.Set<Integer> closed = JournalText.enabled() && chest(inventory) ? hideClose(inventory)
                : java.util.Set.of();
        if (!closed.isEmpty()) {
            page = new HashMap<>(page);
            page.keySet().removeAll(closed);
        }
        if (hideFillers) {
            hideFillers(inventory);
        }
        dressNav(inventory);
        // the menu's own Back goes where the book has it: on the folded corner (the click is passed on, ChromeBack)
        int[] moved = JournalText.enabled() && chest(inventory) ? backToCorner(inventory, page) : null;
        if (moved != null) {
            page = new HashMap<>(page);
            page.remove(moved[0]);
            page.put(moved[1], Mark.BUTTON);
        }
        InventoryView view = player.openInventory(inventory);
        if (view == null || view.getTopInventory() != inventory || !chest(inventory)) {
            return view;
        }
        view.setTitle(page(theme, inventory.getSize() / 9, label == null ? view.getTitle() : label, page,
                calls(inventory)));
        return view;
    }

    /**
     * The title of a kit menu's page. While the journal is on ({@link JournalText#enabled}) every kit menu is a leaf
     * of the book in its theme's frame (2026-12-12, UI pass step 3: "every chest menu at once"): the Journal's
     * leather, paper and folded corner, the plate with the page's name, the way on the strip ("Old Wick › Map" for
     * a title "Old Wick · Map"), and the page motion of the book, since the leaf carries its token. With the journal
     * off, the old kit page.
     */
    static String page(Theme theme, int rows, String label, Map<Integer, Mark> marks,
                       java.util.Collection<Integer> calls) {
        if (!JournalText.enabled()) {
            return title(theme, rows, label, marks, calls);
        }
        return leaf(theme, rows, label, marks, calls).legacy();
    }

    /** A kit menu's page as a leaf of the book ({@link #page}); samples draw it with {@link JournalPage.Leaf#title}. */
    public static JournalPage.Leaf leaf(Theme theme, int rows, String label, Map<Integer, Mark> marks,
                                        java.util.Collection<Integer> calls) {
        // the strip is written in the game's lettering: ornaments of the old titles ("✦", "❦", "«") stay out of it
        String way = label == null ? "" : label.replaceAll("§.", "")
                .replaceAll("[^\\p{L}\\p{N} .,'’:!?&()+/·-]", " ").replaceAll(" {2,}", " ").trim();
        JournalPage.Leaf leaf = JournalPage.leaf(theme, rows, null, way);
        if (marks != null) {
            marks.forEach(leaf::mark);
        }
        if (calls != null) {
            calls.forEach(leaf::call);
        }
        return leaf;
    }

    /**
     * Opens a page that holds the player's own things (a sack, a loot chest): a pocket under every slot and nothing
     * in it touched: no filler is hidden, no arrow gets a button's icon. With the journal off it gets the kit page.
     */
    public static InventoryView openStore(Player player, Inventory inventory, Theme theme, String label) {
        if (inventory == null) {
            return null;
        }
        InventoryView view = player.openInventory(inventory);
        if (view == null || view.getTopInventory() != inventory || !chest(inventory)) {
            return view;
        }
        Map<Integer, Mark> pockets = block(new HashMap<>(), 0, inventory.getSize() - 1, Mark.POCKET);
        view.setTitle(page(theme, inventory.getSize() / 9, label == null ? view.getTitle() : label, pockets, null));
        return view;
    }

    /** Redraws the page of the menu {@code player} has open (after it moved its items about). */
    public static void retitle(Player player, Theme theme, String label) {
        InventoryView view = player.getOpenInventory();
        Inventory top = view.getTopInventory();
        if (!chest(top)) {
            return;
        }
        hideFillers(top);
        if (JournalText.enabled()) {
            dressNav(top);
            backToCorner(top, null);
        }
        view.setTitle(page(theme, top.getSize() / 9, label, marks(top), calls(top)));
    }

    // ------------------------------------------------------------------------------------------------ the call

    /**
     * Marks {@code item} as the one thing to click now (2026-11-29, Robb: what a lesson wants must really stand out,
     * drawn by our own pack, not only the enchantment glint): a page opened by {@link #open} or
     * {@link JournalPage#open} draws the call ring round its slot, and the item glints. Returns the item.
     */
    public static ItemStack call(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return item;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.getPersistentDataContainer().set(CALL_KEY, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
        meta.setEnchantmentGlintOverride(true);
        item.setItemMeta(meta);
        return item;
    }

    /** True when {@code item} was marked by {@link #call}. */
    public static boolean called(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(CALL_KEY, org.bukkit.persistence.PersistentDataType.BYTE);
    }

    /** The slots of {@code inventory} that hold a {@link #call called} item. */
    public static java.util.SortedSet<Integer> calls(Inventory inventory) {
        java.util.SortedSet<Integer> out = new java.util.TreeSet<>();
        if (inventory == null) {
            return out;
        }
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (called(inventory.getItem(slot))) {
                out.add(slot);
            }
        }
        return out;
    }

    /** The call ring round {@code slot} of a title being built (cursor in GUI x, like the marks). */
    static void appendCall(StringBuilder out, int[] cursor, int slot, int rows) {
        if (slot < 0) {
            return;
        }
        if (slot >= rows * 9) {
            // a raw view slot in the player's own inventory (three rows, then the hotbar): only under a six-row
            // chest, where the pack has the glyphs (gen_journal_art: call_inv_0..3)
            int below = slot - rows * 9;
            if (rows != 6 || below >= 36) {
                return;
            }
            moveTo(out, cursor, 2 + 18 * (below % 9));
            out.append((char) (CALL + 6 + below / 9));
            cursor[0] += CALL_ADVANCE;
            return;
        }
        moveTo(out, cursor, 2 + 18 * (slot % 9));
        out.append((char) (CALL + slot / 9));
        cursor[0] += CALL_ADVANCE;
    }

    /**
     * The raw view slot of player inventory index {@code index} (0..8 hotbar, 9..35 the three rows) under a chest of
     * {@code rows} rows, for the call ring; -1 for armour and the off hand.
     */
    public static int playerSlot(int rows, int index) {
        if (index >= 9 && index < 36) {
            return rows * 9 + index - 9;
        }
        if (index >= 0 && index < 9) {
            return rows * 9 + 27 + index;
        }
        return -1;
    }

    private static boolean chest(Inventory inventory) {
        return inventory != null && inventory.getType() == InventoryType.CHEST
                && inventory.getSize() % 9 == 0 && inventory.getSize() >= 9 && inventory.getSize() <= 54;
    }

    // ------------------------------------------------------------------------------------------------ items

    /** An empty, tooltip-less filler that the pack draws as nothing: the page shows through. */
    public static ItemStack spacer() {
        ItemStack item = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(" ");
            meta.setCustomModelData(SPACER);
            meta.setHideTooltip(true);
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Puts pack icon {@code cmd} on {@code item} (the icon's own material) and returns it. */
    public static ItemStack icon(ItemStack item, int cmd) {
        if (item == null) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(cmd);
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Stained glass with a blank name: a filler (its colour was the old menu's frame; the page draws that now). */
    public static boolean isFiller(ItemStack item) {
        if (item == null || !item.getType().name().endsWith("STAINED_GLASS_PANE")) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta == null || !meta.hasDisplayName() || meta.getDisplayName().isBlank() || meta.isHideTooltip();
    }

    private static boolean isNav(ItemStack item) {
        if (navIcon(item) > 0) {
            return true;
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.hasCustomModelData() && NAV.contains(meta.getCustomModelData());
    }

    /**
     * The pack icon a plain navigation button should wear, or 0: a single arrow is Back, Previous or Next by its
     * name; a barrier named Close / Leave / Exit (or the German words) is Close. Anything with a model already, a
     * stack, or a name about arrows (a shop's ammunition) is left alone.
     */
    static int navIcon(ItemStack item) {
        if (item == null || item.getAmount() != 1
                || item.getType() != Material.ARROW && item.getType() != Material.BARRIER) {
            return 0;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null || meta.hasCustomModelData() || !meta.hasDisplayName()) {
            return 0;
        }
        String name = meta.getDisplayName().replaceAll("§.", "").toLowerCase(Locale.ROOT);
        if (item.getType() == Material.BARRIER) {
            return name.matches(".*\\b(close|leave|exit|cancel|schlie(ss|ß)en|verlassen|abbrechen)\\b.*") ? CLOSE : 0;
        }
        if (name.contains("arrow") || name.contains("pfeil")) {
            return 0;
        }
        if (name.matches(".*(→|▶|»|\\bnext\\b|\\bweiter\\b|\\bmore\\b|nächste).*")) {
            return NEXT;
        }
        if (name.matches(".*(◀|\\bprev|\\bprevious\\b|\\bpage\\b|\\bseite\\b|vorherige).*")) {
            return PREV;
        }
        return BACK;
    }

    /** Puts the navigation icons ({@link #navIcon}) on plain back, page and close buttons. */
    public static void dressNav(Inventory inventory) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            int icon = navIcon(item);
            if (icon > 0) {
                inventory.setItem(slot, icon(item.clone(), icon));
            }
        }
    }

    /**
     * Takes the plain Close buttons off a page (a barrier named Close / Schließen, no model of its own): each one
     * becomes an invisible spacer without a tooltip. The menu's own click on that slot keeps working; nobody needs
     * it, Esc closes every page. "Leave", "Cancel" and the like stay: they do something. Returns the slots.
     */
    public static java.util.Set<Integer> hideClose(Inventory inventory) {
        java.util.Set<Integer> slots = new java.util.HashSet<>();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item == null || item.getType() != Material.BARRIER || navIcon(item) != CLOSE) {
                continue;
            }
            ItemMeta meta = item.getItemMeta();
            String name = meta == null ? "" : meta.getDisplayName().replaceAll("§.", "").trim()
                    .toLowerCase(Locale.ROOT);
            if (!name.equals("close") && !name.equals("schließen") && !name.equals("schliessen")) {
                continue;
            }
            inventory.setItem(slot, spacer());
            slots.add(slot);
        }
        return slots;
    }

    /**
     * Moves the menu's one Back button (a single arrow named Back / Zurück) to the book's folded corner, the
     * bottom-left slot, when that slot is free (a filler, or empty and not a pocket). The arrow there remembers the
     * slot it came from ({@link #backFrom}); {@code ChromeBack} passes a click on the corner on to that slot, so
     * the menu's own click logic never learns of the move. Returns {old slot, corner}, or null when nothing moved.
     */
    public static int[] backToCorner(Inventory inventory, Map<Integer, Mark> marks) {
        int corner = inventory.getSize() - 9;
        int from = -1;
        boolean fillers = false;
        ItemStack there = inventory.getItem(corner);
        int cameFrom = backFrom(there);
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (isFiller(item)) {
                fillers = true;
                continue;
            }
            if (slot == corner && cameFrom >= 0 || !isBack(item)) {
                continue;
            }
            if (from >= 0) {
                return null;                 // two Back buttons: the menu means something by that
            }
            from = slot;
        }
        if (cameFrom >= 0) {
            // the corner has it already; a menu that filled itself again in place put a second one at the old slot
            if (from != cameFrom) {
                return null;
            }
            inventory.setItem(from, fillers ? spacer() : null);
            return new int[]{from, corner};
        }
        if (from < 0 || from == corner) {
            return null;
        }
        boolean free = there == null || there.getType().isAir()
                ? marks == null || marks.get(corner) != Mark.POCKET
                : isFiller(there);
        if (!free) {
            return null;
        }
        ItemStack back = inventory.getItem(from).clone();
        ItemMeta meta = back.getItemMeta();
        meta.getPersistentDataContainer().set(BACK_KEY, org.bukkit.persistence.PersistentDataType.INTEGER, from);
        back.setItemMeta(meta);
        inventory.setItem(corner, back);
        // a page without fillers stays one: an unseen pane there would turn its empty slots into pockets
        inventory.setItem(from, fillers ? spacer() : null);
        return new int[]{from, corner};
    }

    /** The slot a Back button on the folded corner came from ({@link #backToCorner}), or -1. */
    public static int backFrom(ItemStack item) {
        if (item == null || item.getType() != Material.ARROW || !item.hasItemMeta()) {
            return -1;
        }
        Integer from = item.getItemMeta().getPersistentDataContainer()
                .get(BACK_KEY, org.bukkit.persistence.PersistentDataType.INTEGER);
        return from == null ? -1 : from;
    }

    /** {@code item} without the corner's memory: the Back button as the menu made it (with its pack icon). */
    public static ItemStack backHome(ItemStack item) {
        ItemStack home = item.clone();
        ItemMeta meta = home.getItemMeta();
        meta.getPersistentDataContainer().remove(BACK_KEY);
        home.setItemMeta(meta);
        return home;
    }

    private static boolean isBack(ItemStack item) {
        if (item == null || item.getType() != Material.ARROW || item.getAmount() != 1 || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        if (!meta.hasDisplayName() || meta.hasCustomModelData() && meta.getCustomModelData() != BACK) {
            return false;
        }
        String name = meta.getDisplayName().replaceAll("§.", "").toLowerCase(Locale.ROOT);
        return name.matches("(.*[^a-zäöü])?(back|zurück|zurueck)([^a-zäöü].*)?");
    }

    /** Turns every filler of {@code inventory} invisible (same item, the spacer model). */
    public static void hideFillers(Inventory inventory) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (!isFiller(item)) {
                continue;
            }
            ItemMeta meta = item.getItemMeta();
            if (meta != null && meta.hasCustomModelData() && meta.getCustomModelData() == SPACER) {
                continue;
            }
            ItemStack hidden = item.clone();
            ItemMeta hiddenMeta = hidden.getItemMeta();
            if (hiddenMeta != null) {
                hiddenMeta.setCustomModelData(SPACER);
                hiddenMeta.setHideTooltip(true);
                hidden.setItemMeta(hiddenMeta);
            }
            inventory.setItem(slot, hidden);
        }
    }

    /**
     * Marks as the contents suggest: nothing under fillers, small seals under navigation buttons; up to
     * {@value #MAX_SEALS} other items get seals (small ones where they touch a neighbour), more get pockets. Empty
     * slots in a menu laid out with fillers are where the player puts things: pockets (up to {@value #MAX_SEALS}
     * of them; more empty space is just space).
     */
    public static Map<Integer, Mark> marks(Inventory inventory) {
        Map<Integer, Mark> marks = new HashMap<>();
        Map<Integer, Boolean> items = new HashMap<>();
        java.util.List<Integer> empty = new java.util.ArrayList<>();
        boolean fillers = false;
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item == null || item.getType().isAir()) {
                empty.add(slot);
                continue;
            }
            if (isFiller(item)) {
                fillers = true;
                continue;
            }
            if (isNav(item)) {
                marks.put(slot, Mark.BUTTON);
            } else {
                items.put(slot, true);
            }
        }
        boolean list = items.size() > MAX_SEALS;
        for (int slot : items.keySet()) {
            if (list) {
                marks.put(slot, Mark.POCKET);
                continue;
            }
            boolean touches = false;
            for (int other : new int[]{slot - 9, slot + 9, slot % 9 > 0 ? slot - 1 : -1, slot % 9 < 8 ? slot + 1 : -1}) {
                touches |= other >= 0 && (items.containsKey(other) || marks.containsKey(other));
            }
            marks.put(slot, touches ? Mark.BUTTON : Mark.SEAL);
        }
        if (fillers && !empty.isEmpty() && empty.size() <= MAX_SEALS) {
            for (int slot : empty) {
                marks.put(slot, Mark.POCKET);
            }
        }
        return marks;
    }

    /** Marks for a block of slots: {@code mark} on every slot from {@code from} to {@code to} (inclusive, by row). */
    public static Map<Integer, Mark> block(Map<Integer, Mark> marks, int from, int to, Mark mark) {
        for (int slot = from; slot <= to; slot++) {
            if (slot % 9 >= from % 9 && slot % 9 <= to % 9) {
                marks.put(slot, mark);
            }
        }
        return marks;
    }

    // ------------------------------------------------------------------------------------------------ title

    /** The legacy title that draws the page: frame, parchment, marks, plate, label. */
    public static String title(Theme theme, int rows, String label, Map<Integer, Mark> marks) {
        return title(theme, rows, label, marks, null);
    }

    /** {@link #title(Theme, int, String, Map)} with the call ring round {@code calls}. */
    public static String title(Theme theme, int rows, String label, Map<Integer, Mark> marks,
                               java.util.Collection<Integer> calls) {
        rows = Math.max(1, Math.min(6, rows));
        StringBuilder out = new StringBuilder("§f");
        int[] cursor = {8};
        moveTo(out, cursor, -40);
        out.append((char) (FRAME + 8 * theme.ordinal() + rows));
        cursor[0] += PAGE_ADVANCE;
        moveTo(out, cursor, -40);
        out.append((char) (PAGE + rows));
        cursor[0] += PAGE_ADVANCE;
        for (int slot = 0; slot < rows * 9; slot++) {
            Mark mark = marks == null ? null : marks.get(slot);
            if (mark == null) {
                continue;
            }
            int row = slot / 9;
            int col = slot % 9;
            int glyph = switch (mark) {
                case SEAL -> SEAL_GLYPH;
                case BUTTON -> BUTTON_GLYPH;
                case POCKET -> (pocket(marks, slot - 9) ? 1 : 0)
                        | (row < rows - 1 && pocket(marks, slot + 9) ? 2 : 0)
                        | (col > 0 && pocket(marks, slot - 1) ? 4 : 0)
                        | (col < 8 && pocket(marks, slot + 1) ? 8 : 0);
            };
            moveTo(out, cursor, 6 + 18 * col);
            out.append((char) (MARK + 32 * row + glyph));
            cursor[0] += MARK_ADVANCE;
        }
        if (calls != null) {
            for (int slot : new java.util.TreeSet<>(calls)) {
                appendCall(out, cursor, slot, rows);
            }
        }
        plate(out, cursor, theme, label(label));
        return out.toString();
    }

    /** The frame glyph of {@code theme} for a menu of {@code rows} (drawn from title x -40, advance 257). */
    static char frameGlyph(Theme theme, int rows) {
        return (char) (FRAME + 8 * theme.ordinal() + Math.max(1, Math.min(6, rows)));
    }

    private static boolean pocket(Map<Integer, Mark> marks, int slot) {
        return slot >= 0 && marks.get(slot) == Mark.POCKET;
    }

    /** A label too wide for the plate keeps what follows its last "·" ("MISS LEDGER · OPEN ROADS"), then whole words. */
    static String fit(String text) {
        if (width(text) > MAX_LABEL && text.contains("·")) {
            text = text.substring(text.lastIndexOf('·') + 1).trim();
        }
        boolean cut = false;
        while (width(text) > MAX_LABEL && text.contains(" ")) {
            text = text.substring(0, text.lastIndexOf(' ')).trim();
            cut = true;
        }
        if (cut) {
            // a name cut after "OF THE" reads like a mistake: end it on its last real word
            text = text.replaceAll("( (OF|THE|AND|A|AN|IN|DER|DIE|DAS|DES|DEM|DEN|VON|UND|IM))+$", "");
        }
        while (!text.isEmpty() && width(text) > MAX_LABEL) {
            text = text.substring(0, text.length() - 1).trim();
        }
        return text;
    }

    static void plate(StringBuilder out, int[] cursor, Theme theme, String text) {
        text = fit(text);
        int tw = Math.max(1, width(text));
        int x0 = 88 - (tw + PLATE_EXTRA) / 2;
        int x1 = x0 + tw + PLATE_EXTRA - 1;
        int level = REACH.length - 1;
        while (level > 0 && (x0 - REACH[level] < 8 || x1 + REACH[level] > 167)) {
            level--;
        }
        int base = PLATE + 16 * theme.ordinal();
        int lx = x0 + LABEL_DX;
        moveTo(out, cursor, lx - LEFT_W[level]);
        out.append((char) (base + level));
        cursor[0] += LEFT_W[level] + 1;
        int x = lx;
        int rest = tw;
        for (int i = FILLS.length - 1; i >= 0; i--) {
            while (rest >= FILLS[i]) {
                moveTo(out, cursor, x);
                out.append((char) (base + 8 + i));
                cursor[0] += FILLS[i] + 1;
                x += FILLS[i];
                rest -= FILLS[i];
            }
        }
        moveTo(out, cursor, lx + tw);
        out.append((char) (base + 4 + level));
        cursor[0] += RIGHT_W[level] + 1;
        moveTo(out, cursor, lx);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ' ') {
                moveTo(out, cursor, cursor[0] + SPACE_W + 1);
                continue;
            }
            int index = LETTERS.indexOf(c);
            out.append((char) (LETTER + index));
            cursor[0] += LETTER_WIDTHS.charAt(index) - '0' + 1;
        }
    }

    static void moveTo(StringBuilder out, int[] cursor, int x) {
        out.append(BookPage.space(x - cursor[0]));
        cursor[0] = x;
    }

    /** Plate text of a title: colour codes and symbols the plate has no letter for dropped, umlauts spelled out. */
    public static String label(String title) {
        if (title == null) {
            return "";
        }
        String text = title.replaceAll("§.", "").toUpperCase(Locale.ROOT)
                .replace("Ä", "AE").replace("Ö", "OE").replace("Ü", "UE").replace("ẞ", "SS")
                .replace("ß", "SS").replace('—', '-').replace('–', '-').replace('•', '·')
                .replace('→', '-').replace('←', '-');
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ' ' || LETTERS.indexOf(c) >= 0) {
                out.append(c);
            }
        }
        return out.toString().replaceAll(" {2,}", " ").trim().replaceAll("^[·\\-:]+|[·\\-:]+$", "").trim();
    }

    /** Width of plate text in the caps (letters 1..5 px, 1 px apart; a space is 3). */
    public static int width(String text) {
        int width = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            width += (c == ' ' ? SPACE_W : LETTER_WIDTHS.charAt(LETTERS.indexOf(c)) - '0') + 1;
        }
        return Math.max(0, width - 1);
    }
}
