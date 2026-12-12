package de.aetherion.core.api;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A page of one of the journal's books (an isle's journal under Atlas, 2026-12-12): a six-row sub-page written like
 * the journal's own pages. One thing per line, its icon in column 0 (left page) or 5 (right page) and its name in
 * ink beside it, the whole line clickable and carrying the icon's tooltip; small buttons on the bottom row; Back on
 * the folded corner, always bottom left, always one level up. There is no Close button: Esc closes.
 *
 * <p>The plugin keeps its own holder and click map: {@link #line} and {@link #button} return the slots to bind.
 * While the journal is off ({@link JournalText#enabled}) the same inventory opens as a kit page in the plugin's
 * frame; the names then live in the tooltips only.
 */
public final class JournalBook {

    public static final int SIZE = 54;
    /** The folded corner: the bottom-left slot of a six-row page. */
    public static final int BACK_SLOT = 45;
    /** Lines per page. */
    public static final int ROWS = 5;

    private final JournalPage.Chapter chapter;
    private final String label;
    private final ItemStack[] items = new ItemStack[SIZE];
    private final Map<Integer, ChromePage.Mark> marks = new HashMap<>();
    private final List<JournalPage.Line> lines = new ArrayList<>();
    private final List<Integer> picked = new ArrayList<>();
    private final List<Integer> calls = new ArrayList<>();
    private int order = -1;

    private JournalBook(JournalPage.Chapter chapter, String label) {
        this.chapter = chapter;
        this.label = label;
    }

    /** A page under {@code chapter}; {@code label} is the way to it from the chapter ("Atlas · Grove · Mastery"). */
    public static JournalBook of(JournalPage.Chapter chapter, String label) {
        return new JournalBook(chapter, label);
    }

    /** A page of an Atlas book: {@code way} from the book down ("Grove", "Mastery"). */
    public static JournalBook atlas(String... way) {
        return new JournalBook(JournalPage.Chapter.ATLAS, "Atlas · " + String.join(" · ", way));
    }

    /**
     * A line: {@code icon} in column 0 or 5 of {@code row} 0..4 and {@code text} beside it (two short lines from row
     * 1 on, see {@link JournalPage#fits}). Returns the line's slots, the icon's first: bind the click to all of them.
     */
    public int[] line(int row, boolean right, ItemStack icon, String text, JournalPage.Ink ink) {
        if (row < 0 || row >= ROWS || icon == null) {
            return new int[0];
        }
        int first = JournalPage.slot(row, right);
        int[] slots = {first, first + 1, first + 2, first + 3};
        items[first] = icon;
        ItemStack carrier = carrier(icon);
        for (int i = 1; i < slots.length; i++) {
            items[slots[i]] = carrier.clone();
        }
        write(row, right, text, ink);
        return slots;
    }

    /** A line's seal and words without its items: what {@link #line} draws (samples draw pages without a server). */
    public JournalBook write(int row, boolean right, String text, JournalPage.Ink ink) {
        if (row >= 0 && row < ROWS) {
            marks.put(JournalPage.slot(row, right), ChromePage.Mark.BUTTON);
            if (text != null && !text.isBlank()) {
                lines.add(new JournalPage.Line(row, right, text, ink == null ? JournalPage.Ink.INK : ink));
            }
        }
        return this;
    }

    /** A button's seal without its item ({@link #button}, {@link #back}). */
    public JournalBook seal(int slot) {
        if (slot >= 0 && slot < SIZE) {
            marks.put(slot, ChromePage.Mark.BUTTON);
        }
        return this;
    }

    /** The page as a picture, one word per row ({@link JournalPage.Leaf#layout}): where something lies. */
    public String layout() {
        StringBuilder out = new StringBuilder();
        for (int slot = 0; slot < SIZE; slot++) {
            if (slot > 0 && slot % 9 == 0) {
                out.append('/');
            }
            ChromePage.Mark mark = marks.get(slot);
            out.append(mark == ChromePage.Mark.BUTTON ? 'B' : mark == ChromePage.Mark.POCKET ? 'P' : mark == null ? '.' : 'S');
        }
        return out.toString();
    }

    /** A small button on its seal (the bottom row: a switch, "stop pointing", a page turn). Returns the slot. */
    public int button(int slot, ItemStack icon) {
        if (slot < 0 || slot >= SIZE || icon == null) {
            return -1;
        }
        items[slot] = icon;
        marks.put(slot, ChromePage.Mark.BUTTON);
        return slot;
    }

    /** An item in a pocket (a list page's entries). Returns the slot. */
    public int pocket(int slot, ItemStack icon) {
        if (slot < 0 || slot >= SIZE || icon == null) {
            return -1;
        }
        items[slot] = icon;
        marks.put(slot, ChromePage.Mark.POCKET);
        return slot;
    }

    /** Back on the folded corner: {@code above} is the page it leads to, in the player's language ("Atlas"). */
    public int back(boolean german, String above) {
        ItemStack item = new ItemStack(Material.ARROW);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(german ? "§eZurück" : "§eBack");
            meta.setLore(List.of((german ? "§7Zu: §f" : "§7To: §f") + above));
            item.setItemMeta(meta);
        }
        items[BACK_SLOT] = ChromePage.icon(item, ChromePage.BACK);
        marks.put(BACK_SLOT, ChromePage.Mark.BUTTON);
        return BACK_SLOT;
    }

    /** Gold under the slot that is chosen. */
    public JournalBook pick(int slot) {
        picked.add(slot);
        return this;
    }

    /** The call ring round the slot to click now (the step that is due). */
    public JournalBook call(int slot) {
        calls.add(slot);
        return this;
    }

    /** The page's place among its neighbours (a page number): a higher one glides in from the right. */
    public JournalBook order(int position) {
        this.order = position;
        return this;
    }

    public ItemStack item(int slot) {
        return slot < 0 || slot >= SIZE ? null : items[slot];
    }

    JournalPage.Leaf leaf() {
        JournalPage.Leaf leaf = JournalPage.leaf(chapter, SIZE / 9, label);
        marks.forEach(leaf::mark);
        picked.forEach(leaf::pick);
        calls.forEach(leaf::call);
        for (JournalPage.Line line : lines) {
            leaf.line(line.row(), line.right(), line.text(), line.ink());
        }
        if (order >= 0) {
            leaf.order(order);
        }
        return leaf;
    }

    /** The page's title as the journal draws it (samples, tests). */
    public net.kyori.adventure.text.Component title() {
        return leaf().title();
    }

    /** The filled inventory with the page as its title. Open it with {@link #open}. */
    public Inventory inventory(InventoryHolder holder) {
        Inventory inventory = JournalText.enabled()
                ? Bukkit.createInventory(holder, SIZE, leaf().title())
                : Bukkit.createInventory(holder, SIZE, last());
        inventory.setContents(items.clone());
        return inventory;
    }

    /** Opens {@link #inventory}: the journal's page, or the kit page in {@code fallback} while the journal is off. */
    public InventoryView open(Player player, Inventory inventory, ChromePage.Theme fallback) {
        if (JournalText.enabled()) {
            return player.openInventory(inventory);
        }
        return ChromePage.open(player, inventory, fallback, last(), Map.copyOf(marks));
    }

    /** One level up from a book's front page: the chapter's spread in the journal. */
    public static void up(Player player, JournalPage.Chapter chapter) {
        ProgressAccess progress = AetherServices.progress();
        if (progress == null) {
            player.closeInventory();
            return;
        }
        progress.openManager(player, chapter);
    }

    private String last() {
        String[] parts = label.split("·");
        return parts[parts.length - 1].trim();
    }

    /** The invisible rest of a line: it carries the icon's tooltip, so the words answer the mouse too. */
    private static ItemStack carrier(ItemStack icon) {
        ItemStack item = ChromePage.spacer();
        ItemMeta source = icon.getItemMeta();
        ItemMeta meta = item.getItemMeta();
        if (meta != null && source != null) {
            meta.setHideTooltip(false);
            meta.displayName(source.displayName());
            meta.lore(source.lore());
            item.setItemMeta(meta);
        }
        return item;
    }
}
