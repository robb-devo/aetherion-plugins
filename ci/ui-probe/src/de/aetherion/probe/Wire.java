package de.aetherion.probe;

import de.aetherion.core.api.BookPage;
import de.aetherion.core.api.InventoryVeil;
import de.aetherion.core.api.JournalPage;
import de.aetherion.core.api.JournalPage.Chapter;
import de.aetherion.core.api.JournalPage.Ink;
import de.aetherion.core.api.JournalText;
import de.aetherion.core.api.PageMotion;
import de.aetherion.items.menu.JournalArt;
import de.aetherion.items.util.ManagerChrome;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * CI only: the real wire. Core's {@link PageMotion} (the classes of the built AetherionCore and AetherionItems jars
 * lie in the probe's jar, run.sh) listens to OPEN_WINDOW through ProtocolLib exactly as on a live server and marks
 * the pages named {@code *wire_*}; the numbers are the ones Items configures it with. Apart from UiProbe, so the
 * gallery still runs when these classes or ProtocolLib are missing.
 *
 * <p>The pages of the walk are drawn here, in the server, the way the menus draw them: a page is known to the wire
 * by a token that only means something in the JVM that drew it ({@code PageMeta}), so a title read from the samples
 * file would be a page of nobody's (it would only get the old soft fade).
 */
final class Wire {

    private static boolean installed;

    private Wire() {
    }

    static void set(JavaPlugin plugin, boolean on) {
        if (!on) {
            PageMotion.configure(null);
            return;
        }
        if (!Bukkit.getPluginManager().isPluginEnabled("ProtocolLib")) {
            throw new IllegalStateException("ProtocolLib is not enabled");
        }
        if (!installed) {
            PageMotion.install(plugin);
            InventoryVeil.install(plugin);
            installed = true;
        }
        JournalText.setEnabled(true);
        PageMotion.Table table = JournalArt.pageMotion();
        PageMotion.configure(table);
        PageMotion.reader(JournalArt::german);
        // Once through everything the first page needs (fonts' widths, the art's numbers, the JSON codec): on a
        // cold server the first page left a quarter of a second after its start tick, its unfolding already over
        // (run 184660d3). A live server is as cold only for the first Journal after a restart.
        Component today = page("wire_book_opens", Component.empty());
        Component workshop = page("wire_turn_forward", Component.empty());
        for (Component warm : new Component[] {PageMotion.preview(today, null, 0, table),
                PageMotion.preview(workshop, today, 0, table)}) {
            GsonComponentSerializer.gson().deserialize(GsonComponentSerializer.gson().serialize(warm));
        }
    }

    // ------------------------------------------------------------------------------------------------ a kit menu

    /** The probe's own kit menu: Back at slot 49, Close at 53, as dozens of menus in the plugins have them. */
    private static final class Board implements org.bukkit.inventory.InventoryHolder {
        private org.bukkit.inventory.Inventory inventory;

        @Override
        public org.bukkit.inventory.Inventory getInventory() {
            return inventory;
        }
    }

    private static final int BOARD_BACK = 49;
    private static boolean boardInstalled;

    /**
     * Opens a kit menu the way the plugins do ({@code ChromePage.open}): the page must show Back on the folded
     * corner and no Close. Its click logic knows Back only at slot {@value #BOARD_BACK}: a click there opens the page
     * "Back worked". drive.py clicks the corner; Core's ChromeBack has to hand that click on.
     */
    static void kit(JavaPlugin plugin, org.bukkit.entity.Player player) {
        if (!boardInstalled) {
            de.aetherion.core.api.ChromeBack.install(plugin);
            Bukkit.getPluginManager().registerEvents(new org.bukkit.event.Listener() {
                @org.bukkit.event.EventHandler
                public void onClick(org.bukkit.event.inventory.InventoryClickEvent event) {
                    if (!(event.getView().getTopInventory().getHolder() instanceof Board)) {
                        return;
                    }
                    event.setCancelled(true);
                    org.bukkit.inventory.ItemStack item = event.getCurrentItem();
                    plugin.getLogger().info("[probe] board click raw " + event.getRawSlot() + " "
                            + (item == null ? "nothing" : item.getType().name()));
                    if (event.getRawSlot() == BOARD_BACK && item != null
                            && item.getType() == org.bukkit.Material.ARROW) {
                        Board next = new Board();
                        next.inventory = Bukkit.createInventory(next, 27, "§8Probe Board · Back worked");
                        next.inventory.setItem(13, named(org.bukkit.Material.EMERALD, "§aBack worked"));
                        de.aetherion.core.api.ChromePage.open((org.bukkit.entity.Player) event.getWhoClicked(),
                                next.inventory, de.aetherion.core.api.ChromePage.Theme.FORGE);
                    }
                }
            }, plugin);
            boardInstalled = true;
        }
        Board board = new Board();
        board.inventory = Bukkit.createInventory(board, 54, "§8Probe Board · Menu");
        for (int slot = 0; slot < 54; slot++) {
            board.inventory.setItem(slot, named(org.bukkit.Material.GRAY_STAINED_GLASS_PANE, " "));
        }
        board.inventory.setItem(20, named(org.bukkit.Material.PAPER, "§fOne"));
        board.inventory.setItem(22, named(org.bukkit.Material.BOOK, "§fTwo"));
        board.inventory.setItem(24, named(org.bukkit.Material.COMPASS, "§fThree"));
        board.inventory.setItem(BOARD_BACK, named(org.bukkit.Material.ARROW, "§7Back"));
        board.inventory.setItem(53, named(org.bukkit.Material.BARRIER, "§cClose"));
        de.aetherion.core.api.ChromePage.open(player, board.inventory, de.aetherion.core.api.ChromePage.Theme.FORGE);
    }

    private static org.bukkit.inventory.ItemStack named(org.bukkit.Material material, String name) {
        org.bukkit.inventory.ItemStack item = new org.bukkit.inventory.ItemStack(material);
        org.bukkit.inventory.meta.ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        item.setItemMeta(meta);
        return item;
    }

    /** The page of the walk's step {@code name} ("move_wire_turn_forward"), or {@code fallback} for a name not known. */
    static Component page(String name, Component fallback) {
        String step = name.substring(name.indexOf("wire_") + 5);
        return switch (step) {
            case "book_opens", "shut_and_book_opens" -> spread(Chapter.TODAY, "Today", 1,
                    new String[] {"Otto's second order", "!Turn in 2", "!Mining: Kalle's shaft"},
                    new String[] {"Path 3/9", "Level 14"});
            case "turn_forward", "fold_to_workshop" -> spread(Chapter.WORKSHOP, "Workshop", -1,
                    new String[] {"Crafting", "Recipes", "!Anvil"}, new String[] {"Shop", "Bazaar", "~Auction House"});
            case "turn_backward", "same_page_again" -> spread(Chapter.CHARACTER, "Character", -1,
                    new String[] {"Stats", "Skills", "Pets"}, new String[] {"Storage", "Stash", "Loadouts"});
            case "unfold_shop", "fold_to_shop" -> ManagerChrome.title(ManagerChrome.Page.SHOP, List.of(
                    new BookPage.Caption(4, "1,250", BookPage.State.OPEN),
                    new BookPage.Caption(19, "Boosts", BookPage.State.OPEN),
                    new BookPage.Caption(22, "Materials", BookPage.State.OPEN),
                    new BookPage.Caption(25, "Exclusive", BookPage.State.LOCKED)));
            case "unfold_boosts" -> ManagerChrome.title(ManagerChrome.Page.SHOP_BOOSTS, List.of(
                    new BookPage.Caption(4, "1,250", BookPage.State.OPEN),
                    new BookPage.Caption(19, "120", BookPage.State.OPEN),
                    new BookPage.Caption(22, "300", BookPage.State.OPEN),
                    new BookPage.Caption(25, "900", BookPage.State.NEXT)));
            case "glide_to_materials" -> ManagerChrome.title(ManagerChrome.Page.SHOP_MATERIALS, List.of(
                    new BookPage.Caption(4, "1,250", BookPage.State.OPEN),
                    new BookPage.Caption(19, "40", BookPage.State.OPEN),
                    new BookPage.Caption(21, "75", BookPage.State.OPEN),
                    new BookPage.Caption(23, "150", BookPage.State.OPEN),
                    new BookPage.Caption(25, "600", BookPage.State.NEXT)));
            default -> fallback;
        };
    }

    /**
     * A chapter on the Journal's home page (one main page, the bookmarks at the far left); a line starting with "!"
     * is amber, with "~" faded. {@code strong}: a line of the upper group (1..) or -1.
     */
    private static Component spread(Chapter chapter, String name, int strong, String[] left, String[] right) {
        Map<Chapter, JournalPage.Look> ribbons = new EnumMap<>(Chapter.class);
        for (Chapter c : Chapter.values()) {
            ribbons.put(c, c == chapter ? JournalPage.Look.ACTIVE : JournalPage.Look.OPEN);
        }
        List<JournalPage.Line> lines = new ArrayList<>();
        for (int side = 0; side < 2; side++) {
            String[] texts = side == 0 ? left : right;
            for (int i = 0; i < texts.length; i++) {
                String text = texts[i];
                Ink ink = text.startsWith("!") ? Ink.AMBER : text.startsWith("~") ? Ink.FADED : Ink.INK;
                lines.add(new JournalPage.Line(i + 1, side == 1, ink == Ink.INK ? text : text.substring(1), ink));
            }
        }
        String[] groups = switch (chapter) {
            case TODAY -> new String[] {"Now", "Where you stand"};
            case WORKSHOP -> new String[] {"Making", "Trading"};
            default -> new String[] {"Who you are", "What you carry"};
        };
        return JournalPage.home(JournalPage.theme(chapter), "Journal · " + name, ribbons,
                strong < 0 ? -1 : JournalPage.homeRow(strong, false), -1, groups[0], groups[1], lines);
    }

    /** True for the steps of the walk that are the Journal's home (a page over the whole window). */
    private static boolean home(String name) {
        String step = name.substring(name.indexOf("wire_") + 5);
        return switch (step) {
            case "book_opens", "shut_and_book_opens", "turn_forward", "fold_to_workshop", "turn_backward",
                 "same_page_again" -> true;
            default -> false;
        };
    }

    /**
     * Opens a page of the walk the way its menu does: the home through {@link InventoryVeil} (the inventory rows
     * under it hidden, as live), a sub-page as a plain chest. So the veil's packets and the page motion meet on
     * this wire exactly as on a live server.
     */
    static void open(org.bukkit.entity.Player player, org.bukkit.inventory.Inventory inventory, String name) {
        if (home(name) && InventoryVeil.available()) {
            InventoryVeil.open(player, inventory, new org.bukkit.inventory.ItemStack[InventoryVeil.LOWER_SLOTS]);
        } else {
            player.openInventory(inventory);
        }
    }
}
