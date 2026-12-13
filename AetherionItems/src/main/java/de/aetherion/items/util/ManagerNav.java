package de.aetherion.items.util;

import de.aetherion.items.AetherionItems;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Shared bottom-left back control for menus opened from the Aetherion Manager.
 */
public final class ManagerNav {

    /** Bottom-left on a 54-slot (double chest) inventory. */
    public static final int SLOT = 45;

    /** Bottom-left on a 45-slot inventory. */
    public static final int SLOT_45 = 36;

    private ManagerNav() {
    }

    public static ItemStack button() {
        return GuiIcons.icon(GuiItems.named(
                Material.ARROW,
                "§eBack",
                de.aetherion.core.api.JournalText.t("§7Return to the Aetherion Manager.")
        ), GuiIcons.BACK);
    }

    /**
     * Back on a page that hangs under {@code home}'s spread: the tooltip names where it leads ("‹ Back to
     * Workshop"). Back is always the bottom-left slot and always goes one level up (docs/journal/STRUCTURE.md).
     */
    public static ItemStack button(de.aetherion.core.api.JournalPage.Chapter home) {
        return to(de.aetherion.core.api.JournalPage.name(home));
    }

    /** Back to a page of that name, one level up ("‹ Back to Shop"). */
    public static ItemStack to(String page) {
        return GuiIcons.icon(GuiItems.named(Material.ARROW, "§e‹ Back to " + page), GuiIcons.BACK);
    }

    /** Back to {@code home}'s spread, wherever the journal's bookmark lies (a page opened by a command). */
    public static void openManager(Player player, de.aetherion.core.api.JournalPage.Chapter home) {
        if (player == null) {
            return;
        }
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin != null && plugin.getManager() != null) {
            plugin.getManager().back(player, home);
            return;
        }
        player.closeInventory();
    }

    public static void openManager(Player player) {
        if (player == null) {
            return;
        }
        AetherionItems plugin = AetherionItems.getInstance();
        if (plugin != null && plugin.getManager() != null) {
            plugin.getManager().back(player);
            return;
        }
        player.closeInventory();
    }
}
