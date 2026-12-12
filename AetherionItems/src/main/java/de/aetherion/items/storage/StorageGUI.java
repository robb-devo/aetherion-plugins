package de.aetherion.items.storage;

import de.aetherion.items.util.GuiIcons;
import de.aetherion.items.util.ManagerChrome;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

public class StorageGUI {

    public static final String MAIN_MENU_TITLE =
            ChatColor.DARK_RED + "Aetherion";

    /** Legacy title string — keep for any external refs; menu uses {@link ManagerChrome#STORAGE}. */
    public static final String STORAGE_TITLE =
            "Aetherion Storage";


    /*
     * =========================================================
     * MAIN MENU
     * =========================================================
     */

    public void openMainMenu(
            Player player
    ) {

        Inventory inventory =
                Bukkit.createInventory(
                        null,
                        27,
                        MAIN_MENU_TITLE
                );


        inventory.setItem(
                11,
                createButton(
                        Material.CHEST,
                        ChatColor.GOLD + t(player, "Storage", "Lager"),
                        ChatColor.GRAY
                                + t(player, "Open your Aetherion Storage.", "Öffne dein Aetherion-Lager.")
                )
        );


        inventory.setItem(
                15,
                createButton(
                        Material.ARMOR_STAND,
                        ChatColor.AQUA + t(player, "Loadouts", "Ausrüstungen"),
                        ChatColor.GRAY
                                + t(player, "Manage your gear loadouts.", "Verwalte deine Ausrüstungen.")
                )
        );


        inventory.setItem(
                22,
                createButton(
                        Material.BARRIER,
                        ChatColor.RED + t(player, "Close", "Schließen"),
                        ChatColor.GRAY
                                + t(player, "Close this menu.", "Dieses Menü schließen.")
                )
        );


        player.openInventory(
                inventory
        );
    }


    /*
     * =========================================================
     * STORAGE
     * =========================================================
     *
     * 54 Slots = echte Doppelchest
     *
     * Slots 0-44:
     * echte Storage-Slots
     *
     * Slots 45-53:
     * UI / Navigation
     */

    public void openStorage(
            Player player,
            Inventory storageInventory,
            int page,
            int unlockedPages
    ) {

        if (
                page < 1
                        || page > StorageInventory.MAX_PAGES
        ) {

            page = 1;
        }


        if (
                page > unlockedPages
        ) {

            page = unlockedPages;
        }


        StorageHolder holder = new StorageHolder(page);
        Inventory inventory =
                Bukkit.createInventory(
                        holder,
                        StorageInventory.PAGE_SIZE,
                        ManagerChrome.title(ManagerChrome.Page.STORAGE, null,
                                unlockedPages > 1 ? "Storage · Page " + page : null)
                );
        holder.bind(inventory);


        /*
         * =====================================================
         * STORAGE ITEMS
         * =====================================================
         */

        for (
                int slot = 0;
                slot < StorageInventory.STORAGE_SIZE;
                slot++
        ) {

            ItemStack item =
                    storageInventory.getItem(
                            slot
                    );


            if (item != null) {

                inventory.setItem(
                        slot,
                        item
                );
            }
        }


        /*
         * =====================================================
         * LOWER UI ROW
         * =====================================================
         */

        for (
                int slot = StorageInventory.UI_START_SLOT;
                slot < StorageInventory.PAGE_SIZE;
                slot++
        ) {

            inventory.setItem(
                    slot,
                    createGlassPane()
            );
        }


        /*
         * =====================================================
         * BACK TO MANAGER
         * =====================================================
         */

        inventory.setItem(45, de.aetherion.items.util.ManagerNav.button(de.aetherion.core.api.JournalPage.Chapter.CHARACTER));


        /*
         * =====================================================
         * PREVIOUS PAGE
         * =====================================================
         */

        if (page > 1) {

            inventory.setItem(
                    46,
                    createButton(
                            Material.ARROW,
                            ChatColor.YELLOW
                                    + t(player, "Previous Page", "Vorige Seite"),
                            ChatColor.GRAY
                                    + t(player, "Go to page ", "Zu Seite ")
                                    + (page - 1)
                                    + "."
                    )
            );

        } else {

            inventory.setItem(
                    46,
                    createButton(
                            Material.ARROW,
                            ChatColor.DARK_GRAY
                                    + t(player, "Previous Page", "Vorige Seite"),
                            ChatColor.GRAY
                                    + t(player, "You are on page 1.", "Du bist auf Seite 1.")
                    )
            );
        }


        /*
         * =====================================================
         * PAGE INDICATOR
         * =====================================================
         */

        inventory.setItem(
                49,
                createButton(
                        Material.PAPER,
                        ChatColor.GOLD
                                + t(player, "Storage Page ", "Lagerseite ")
                                + page
                                + " / "
                                + StorageInventory.MAX_PAGES,
                        ChatColor.GRAY
                                + t(player, "Unlocked pages: ", "Freie Seiten: ")
                                + unlockedPages
                                + " / "
                                + StorageInventory.MAX_PAGES
                )
        );


        /*
         * =====================================================
         * NEXT PAGE / BUY
         * =====================================================
         */

        if (
                page < unlockedPages
        ) {

            inventory.setItem(
                    53,
                    createButton(
                            Material.ARROW,
                            ChatColor.YELLOW
                                    + t(player, "Next Page", "Nächste Seite"),
                            ChatColor.GRAY
                                    + t(player, "Go to page ", "Zu Seite ")
                                    + (page + 1)
                                    + "."
                    )
            );

        } else if (
                unlockedPages
                        < StorageInventory.MAX_PAGES
        ) {

            int nextPage =
                    unlockedPages + 1;

            int cost =
                    getPageCost(
                            nextPage
                    );


            inventory.setItem(
                    51,
                    createButton(
                            Material.CHEST,
                            ChatColor.GREEN
                                    + t(player, "Buy More Slots", "Mehr Platz kaufen"),
                            ChatColor.GRAY
                                    + t(player, "Unlock Storage Page ", "Lagerseite freischalten: ")
                                    + nextPage
                                    + ".",
                            ChatColor.YELLOW
                                    + t(player, "Cost: ", "Kosten: ")
                                    + cost
                                    + t(player, " Chests", " Truhen")
                    )
            );


            inventory.setItem(
                    53,
                    createButton(
                            Material.CHEST,
                            ChatColor.RED
                                    + "Page "
                                    + nextPage
                                    + " Locked",
                            ChatColor.GRAY
                                    + "Purchase the next page",
                            ChatColor.GRAY
                                    + "to unlock it."
                    )
            );

        } else {

            inventory.setItem(
                    51,
                    createButton(
                            Material.NETHER_STAR,
                            ChatColor.GREEN
                                    + "Maximum Storage",
                            ChatColor.GRAY
                                    + "All storage pages",
                            ChatColor.GRAY
                                    + "are unlocked."
                    )
            );


            inventory.setItem(
                    53,
                    createButton(
                            Material.ARROW,
                            ChatColor.DARK_GRAY
                                    + "No Next Page",
                            ChatColor.GRAY
                                    + "Maximum page reached."
                    )
            );
        }


        player.openInventory(
                inventory
        );
    }


    /*
     * =========================================================
     * STORAGE TITLE
     * =========================================================
     */

    public String getStorageTitle(
            int page
    ) {

        return STORAGE_TITLE
                + " - Page "
                + page;
    }


    /*
     * =========================================================
     * PAGE COST
     * =========================================================
     */

    public int getPageCost(
            int page
    ) {

        switch (page) {

            case 2:
                return 16;

            case 3:
                return 32;

            case 4:
                return 48;

            case 5:
                return 64;

            default:
                return 0;
        }
    }


    /*
     * =========================================================
     * GLASS PANE
     * =========================================================
     */

    private ItemStack createGlassPane() {
        // The STORAGE chrome draws the panel and wells; the filler stays invisible.
        return GuiIcons.spacer();
    }


    /*
     * =========================================================
     * BUTTON
     * =========================================================
     */

    private ItemStack createButton(
            Material material,
            String name,
            String... lore
    ) {

        // Page arrows wear the shared pack icons; a dark-grey name is the dimmed one (on a grey pane).
        boolean arrow = material == Material.ARROW;
        boolean off = arrow && name.startsWith(ChatColor.DARK_GRAY.toString());
        boolean previous = name.contains("Previous");

        ItemStack item =
                new ItemStack(
                        off ? Material.GRAY_STAINED_GLASS_PANE : material
                );
        if (arrow) {
            GuiIcons.icon(item, previous
                    ? (off ? GuiIcons.PREV_OFF : GuiIcons.PREV)
                    : (off ? GuiIcons.NEXT_OFF : GuiIcons.NEXT));
        }


        ItemMeta meta =
                item.getItemMeta();


        if (meta == null) {

            return item;
        }


        meta.setDisplayName(
                name
        );


        meta.setLore(
                List.of(
                        lore
                )
        );


        item.setItemMeta(
                meta
        );


        return item;
    }

    /** C4: German accounts read the storage in German. */
    private static String t(Player player, String en, String german) {
        return de.aetherion.core.api.AetherServices.german(player) ? german : en;
    }
}
