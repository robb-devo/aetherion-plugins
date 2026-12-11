package de.aetherion.items.menu.dev;

import de.aetherion.core.api.BookPage;
import de.aetherion.core.api.ChromePage;
import de.aetherion.core.api.JournalPage;
import de.aetherion.core.api.JournalText;
import de.aetherion.items.util.GuiIcons;

import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The dev menu's whole visual layer, in one place for the look pass: every page is a sub-page of the Aether Journal
 * (Core {@link JournalPage.Leaf}: the category's menu frame, the leather and the paper, the title plate "DEV ·
 * WEAPONS"), built from the same glyphs as the Journal, the Skills page and every other menu of ours (pack:
 * {@code tools/gen_journal_art.py}, {@code gen_gui_kit.py}, {@code gen_gui_chrome.py}). No glass, no own art.
 *
 * <p>Three kinds of page, one grid (six rows; row 5 is navigation):
 * <ul>
 *   <li><b>Index</b> (dashboard, category hubs): up to ten entries as journal lines, an icon in column 0 or 5 of
 *   rows 0..4 and its name written in ink beside it ({@link #LINES}); the slots over the text carry the icon's
 *   tooltip and click ({@link #carrier}).</li>
 *   <li><b>Shelf</b> (items, NPC anchors, bosses): rows 0..4, columns 1..3 and 5..7 ({@link #SHELF}), never on the
 *   book's spine (column 4); a long list sits in pockets, a short one on seals.</li>
 *   <li><b>Tool page</b> (skills, ranks, testbots, the isles): laid out by its page; marks read off the slots.</li>
 * </ul>
 * Row 5: Back 45, previous page 47, give the whole page 48, Close 49, page help 50, next page 51, Search 53.
 */
final class DevLook {

    static final int ROWS = 6;
    static final int SIZE = ROWS * 9;

    static final int BACK = 45;
    static final int PREV = 47;
    static final int GIVE_ALL = 48;
    static final int CLOSE = 49;
    static final int INFO = 50;
    static final int NEXT = 51;
    static final int SEARCH = 53;
    /** The dashboard's pins, round Close. */
    static final int[] PINS = {46, 47, 48, 50, 51, 52};

    /** Journal lines: left page first (column 0, rows 0..4), then the right page (column 5). */
    static final int[] LINES = {0, 9, 18, 27, 36, 5, 14, 23, 32, 41};

    /** The columns a shelf or grid uses: both pages of the book, the spine (column 4) left free. */
    static final int[] COLUMNS = {1, 2, 3, 5, 6, 7};

    /** Shelf slots: rows 0..4 of {@link #COLUMNS}. */
    static final int[] SHELF = shelf();

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();

    private DevLook() {
    }

    private static int[] shelf() {
        int[] slots = new int[5 * COLUMNS.length];
        int i = 0;
        for (int row = 0; row < 5; row++) {
            for (int col : COLUMNS) {
                slots[i++] = row * 9 + col;
            }
        }
        return slots;
    }

    /** What a page adds to its title besides its items: written lines, captions, picked slots. */
    static final class Sheet {
        final Map<Integer, String> lines = new HashMap<>();
        final List<BookPage.Caption> captions = new ArrayList<>();
        final Set<Integer> picks = new HashSet<>();
        /** Shelf pages: pockets under every content slot that holds something, whatever their count. */
        boolean pockets;

        /** Writes {@code text} beside the icon in line slot {@code slot} ({@link #LINES}). */
        Sheet line(int slot, String text) {
            if (text != null) {
                lines.put(slot, text);
            }
            return this;
        }

        Sheet caption(int slot, String text) {
            if (text != null && !text.isBlank()) {
                captions.add(new BookPage.Caption(slot, text, BookPage.State.OPEN));
            }
            return this;
        }

        Sheet pick(int slot) {
            picks.add(slot);
            return this;
        }
    }

    /**
     * Puts {@code icon} in line {@code index} (0..9) with its name written beside it, and the three slots over the
     * name answer like the icon.
     */
    static void line(Inventory inventory, Sheet sheet, int index, String name, ItemStack icon) {
        if (index < 0 || index >= LINES.length || icon == null) {
            return;
        }
        int slot = LINES[index];
        inventory.setItem(slot, icon);
        for (int col = 1; col <= 3; col++) {
            inventory.setItem(slot + col, carrier(icon));
        }
        sheet.line(slot, name);
    }

    /** The invisible slot over a written name: no picture, the icon's tooltip and click. */
    static ItemStack carrier(ItemStack icon) {
        ItemStack item = GuiIcons.spacer();
        ItemMeta meta = item.getItemMeta();
        ItemMeta source = icon == null ? null : icon.getItemMeta();
        if (meta != null) {
            meta.setHideTooltip(false);
            meta.setDisplayName(source != null && source.hasDisplayName() ? source.getDisplayName() : " ");
            meta.setLore(source == null ? null : source.getLore());
            item.setItemMeta(meta);
        }
        String action = DevItems.actionOf(icon);
        return action == null ? item : DevItems.tag(item, action);
    }

    static boolean isCarrier(ItemStack item) {
        if (item == null || item.getType() != Material.GRAY_STAINED_GLASS_PANE || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta.hasCustomModelData() && meta.getCustomModelData() == ChromePage.SPACER;
    }

    /** Marks off the page: carriers and empty slots bare, row 5 on small seals, a list in pockets. */
    static Map<Integer, ChromePage.Mark> marks(Inventory inventory, Sheet sheet) {
        Map<Integer, ChromePage.Mark> marks = new HashMap<>();
        List<Integer> content = new ArrayList<>();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item == null || item.getType().isAir() || isCarrier(item) || ChromePage.isFiller(item)) {
                continue;
            }
            if (slot >= 45 || sheet.lines.containsKey(slot)) {
                marks.put(slot, ChromePage.Mark.BUTTON);
            } else {
                content.add(slot);
            }
        }
        boolean list = sheet.pockets || content.size() > 12;
        for (int slot : content) {
            if (list) {
                marks.put(slot, ChromePage.Mark.POCKET);
                continue;
            }
            boolean touches = false;
            for (int other : new int[]{slot - 9, slot + 9, slot % 9 > 0 ? slot - 1 : -1, slot % 9 < 8 ? slot + 1 : -1}) {
                touches |= other >= 0 && other < 45 && content.contains(other);
            }
            marks.put(slot, touches ? ChromePage.Mark.BUTTON : ChromePage.Mark.SEAL);
        }
        return marks;
    }

    /** Opens the page: Journal sub-page while the journal is on, the kit page of the same theme otherwise. */
    static void show(Player player, Inventory inventory, ChromePage.Theme theme, String plate, Sheet sheet) {
        Map<Integer, ChromePage.Mark> marks = marks(inventory, sheet);
        ChromePage.dressNav(inventory);
        if (!JournalText.enabled()) {
            ChromePage.open(player, inventory, theme, plate, marks, true);
            return;
        }
        ChromePage.hideFillers(inventory);
        InventoryView view = player.openInventory(inventory);
        if (view == null || view.getTopInventory() != inventory) {
            return;
        }
        JournalPage.Leaf leaf = JournalPage.leaf(theme, ROWS, null, plate);
        marks.forEach(leaf::mark);
        sheet.picks.forEach(leaf::pick);
        sheet.lines.forEach((slot, text) -> leaf.line(slot / 9, slot % 9 >= 5, text, JournalPage.Ink.INK));
        leaf.captions(sheet.captions);
        view.setTitle(LEGACY.serialize(leaf.title()));
    }

    /** Page-change sound: hubs chime, Danger hums, pages turn. */
    static void sound(Player player, DevMenu.Page page) {
        DevTheme.Info info = DevTheme.info(page);
        if (page == DevMenu.Page.ROOT) {
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.35f, 1.8f);
        } else if (info.cat() == DevTheme.Cat.DANGER) {
            player.playSound(player.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.45f, 0.7f);
        } else if (info.title() == null) {
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.2f);
        } else {
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.7f, 1.3f);
        }
    }
}
