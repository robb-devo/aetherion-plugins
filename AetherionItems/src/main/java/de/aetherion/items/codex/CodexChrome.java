package de.aetherion.items.codex;

import de.aetherion.items.AetherionItems;
import de.aetherion.items.progress.ProgressionService;
import de.aetherion.items.util.GuiIcons;
import de.aetherion.items.util.GuiItems;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared page chrome for the Codex. The Codex's front page is its contents page (the four books as tiles, no
 * tabs); the four books (Collection, Bestiary, Bosses, Milestones) share one tab strip, so each is one click from
 * the others, and Back, bottom left, leads one level up: from a book to the contents page, from there to the
 * Journal (docs/journal/STRUCTURE.md). No Close button: Esc closes.
 *
 * <pre>
 * row 0  [Collection][Bestiary][Bosses][Milestones][ HEADER ][ ][ ][tool][tool]
 * row 5  [Back][ ][Prev][Sort][ ][Filter][Next][ ][ ]
 * </pre>
 */
public final class CodexChrome {

    public enum Tab {
        /** The contents page: not a tab (Back leads there). */
        HUB(-1),
        COLLECTION(0),
        BESTIARY(1),
        JOURNAL(2),
        MILESTONES(3);

        private final int slot;

        Tab(int slot) {
            this.slot = slot;
        }

        public int slot() {
            return slot;
        }
    }

    public static final int HEADER = 4;
    public static final int TOOL_A = 7;
    public static final int TOOL_B = 8;
    public static final int BACK = de.aetherion.items.util.ManagerNav.SLOT;
    public static final int PREV = 47;
    public static final int SORT = 48;
    /** The middle of the bottom row: an entry's Claim button. (There is no Close: Esc closes.) */
    public static final int CLAIM = 49;
    public static final int FILTER = 50;
    public static final int NEXT = 51;

    public static final int[] BODY_SLOTS = {
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };
    public static final int[] SIDE_SLOTS = {18, 26, 27, 35, 36, 44};

    private CodexChrome() {
    }

    // ------------------------------------------------------------------ frame

    /** Fills the page: black header row, gray body, the tab strip, and the nav basics. */
    public static void frame(Inventory inventory, Player player, Tab active) {
        ItemStack header = pane(Material.BLACK_STAINED_GLASS_PANE);
        ItemStack body = pane(Material.GRAY_STAINED_GLASS_PANE);
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, (slot < 9 || slot >= inventory.getSize() - 9 ? header : body).clone());
        }
        if (active == Tab.HUB) {
            return;     // the contents page shows the books as tiles
        }
        for (Tab tab : Tab.values()) {
            if (tab.slot() >= 0) {
                inventory.setItem(tab.slot(), tabItem(player, tab, tab == active));
            }
        }
    }

    /** Tints the side columns of the body in a category's pane color. */
    public static void sides(Inventory inventory, Material paneColor) {
        ItemStack pane = pane(paneColor);
        for (int slot : SIDE_SLOTS) {
            inventory.setItem(slot, pane.clone());
        }
    }

    public static void row(Inventory inventory, int row, Material paneColor) {
        ItemStack pane = pane(paneColor);
        for (int slot = row * 9; slot < row * 9 + 9; slot++) {
            inventory.setItem(slot, pane.clone());
        }
    }

    /** Every page has chrome, so blank panes are invisible spacers whatever colour the caller asks for. */
    public static ItemStack pane(Material material) {
        return GuiIcons.spacer();
    }

    public static ItemStack back(String to) {
        return de.aetherion.items.util.ManagerNav.to(to);
    }

    public static ItemStack prev(int page, int pages) {
        return GuiIcons.icon(GuiItems.named(Material.ARROW, "§ePrevious Page", "§7Page §f" + (page - 1) + "§8/§7" + pages),
                GuiIcons.PREV);
    }

    public static ItemStack next(int page, int pages) {
        return GuiIcons.icon(GuiItems.named(Material.ARROW, "§eNext Page", "§7Page §f" + (page + 1) + "§8/§7" + pages),
                GuiIcons.NEXT);
    }

    // ------------------------------------------------------------------ tabs

    private static ItemStack tabItem(Player player, Tab tab, boolean active) {
        String locked = gate(player, tab);
        if (locked != null && !active) {
            return GuiItems.named(Material.GRAY_DYE, "§8" + tabName(tab) + " §7· Locked", locked);
        }
        List<String> lore = new ArrayList<>();
        lore.add("§8" + tabBlurb(tab));
        String status = tabStatus(player, tab);
        if (status != null) {
            lore.add(status);
        }
        lore.add("");
        lore.add(active ? "§a▶ You are here" : "§eClick to open");
        ItemStack item = GuiItems.named(tabIcon(tab), (active ? "§a▶ " : tabColor(tab)) + tabName(tab), lore);
        return active ? glint(item) : item;
    }

    private static String tabName(Tab tab) {
        return switch (tab) {
            case HUB -> "Aetherion Codex";
            case COLLECTION -> "Collection";
            case BESTIARY -> "Bestiary";
            case JOURNAL -> "Bosses";
            case MILESTONES -> "Milestones";
        };
    }

    private static String tabColor(Tab tab) {
        return switch (tab) {
            case HUB -> "§d";
            case COLLECTION -> "§a";
            case BESTIARY -> "§6";
            case JOURNAL -> "§5";
            case MILESTONES -> "§e";
        };
    }

    private static Material tabIcon(Tab tab) {
        return switch (tab) {
            case HUB -> Material.ENCHANTED_BOOK;
            case COLLECTION -> Material.IRON_PICKAXE;
            case BESTIARY -> Material.BONE;
            case JOURNAL -> Material.WRITABLE_BOOK;
            case MILESTONES -> Material.BEACON;
        };
    }

    private static String tabBlurb(Tab tab) {
        return switch (tab) {
            case HUB -> "Every ledger on one page.";
            case COLLECTION -> "Everything you gathered, tiered.";
            case BESTIARY -> "Everything you fought, tiered.";
            case JOURNAL -> "Bosses and what they drop.";
            case MILESTONES -> "Permanent perks from the ledgers.";
        };
    }

    private static String tabStatus(Player player, Tab tab) {
        CodexService service = CodexRewards.service();
        if (service == null) {
            return null;
        }
        return switch (tab) {
            case HUB -> {
                int ready = CodexRewards.claimableTotal(player);
                yield ready > 0 ? "§e" + ready + " reward" + (ready == 1 ? "" : "s") + " to claim" : null;
            }
            case COLLECTION -> ledgerStatus(service, player, CodexBook.Ledger.COLLECTION);
            case BESTIARY -> ledgerStatus(service, player, CodexBook.Ledger.BESTIARY);
            default -> null;
        };
    }

    private static String ledgerStatus(CodexService service, Player player, CodexBook.Ledger ledger) {
        CodexBook.Summary summary = CodexBook.summary(service, player, ledger);
        String line = "§7Level §f" + summary.level();
        if (summary.claimableTiers() > 0) {
            line += " §8· §e" + summary.claimableTiers() + " to claim";
        }
        return line;
    }

    /** Hint when a tab is still locked by progression, or {@code null} when it's open. */
    public static String gate(Player player, Tab tab) {
        AetherionItems plugin = AetherionItems.getInstance();
        ProgressionService progress = plugin == null ? null : plugin.progress();
        if (progress == null || player == null) {
            return null;
        }
        return switch (tab) {
            case COLLECTION -> progress.collection(player) ? null : progress.collectionHint();
            case BESTIARY -> progress.bestiary(player) ? null : progress.bestiaryHint();
            case JOURNAL -> progress.journal(player) || !ChronicleGUI.pages(player).isEmpty() ? null : progress.journalHint();
            default -> null;
        };
    }

    /** Hint while the skills are still locked, or {@code null}: the Milestones page links to them. */
    public static String skillsGate(Player player) {
        AetherionItems plugin = AetherionItems.getInstance();
        ProgressionService progress = plugin == null ? null : plugin.progress();
        if (progress == null || player == null) {
            return null;
        }
        return progress.skills(player) ? null : progress.hint(player, ProgressionService.Flag.SKILLS);
    }

    /** Handles a click on the tab strip. Returns true when {@code slot} was a tab. */
    public static boolean clickTab(Player player, int slot, Tab active) {
        if (active == Tab.HUB) {
            return false;
        }
        for (Tab tab : Tab.values()) {
            if (tab.slot() != slot) {
                continue;
            }
            if (tab == active) {
                return true;
            }
            String locked = gate(player, tab);
            if (locked != null) {
                player.sendMessage(locked);
                player.playSound(player.getLocation(), Sound.BLOCK_IRON_TRAPDOOR_CLOSE, 0.6f, 0.8f);
                return true;
            }
            player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.6f, 1.0f);
            CodexMenus.open(player, tab);
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ bits

    public static ItemStack glint(ItemStack item) {
        if (item == null) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setEnchantmentGlintOverride(true);
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);
            GuiItems.hideVanilla(meta);
            item.setItemMeta(meta);
        }
        return item;
    }

    public static void click(Player player) {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.2f);
    }

    public static void deny(Player player) {
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.5f, 0.7f);
    }
}
