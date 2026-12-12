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

    /** Bottom-left on a 27-slot inventory. */
    public static final int SLOT_27 = 18;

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

    /** Soft open for plugins that may not hard-depend on Items at compile time. */
    public static void openManagerReflect(Player player) {
        if (player == null) {
            return;
        }
        try {
            Class<?> type = Class.forName("de.aetherion.items.AetherionItems");
            Object plugin = type.getMethod("getInstance").invoke(null);
            if (plugin == null) {
                player.closeInventory();
                return;
            }
            Object manager = plugin.getClass().getMethod("getManager").invoke(plugin);
            if (manager == null) {
                player.closeInventory();
                return;
            }
            // Back to the chapter the player came from (the journal); older Items builds only know open.
            java.lang.reflect.Method back;
            try {
                back = manager.getClass().getMethod("back", Player.class);
            } catch (NoSuchMethodException old) {
                back = manager.getClass().getMethod("open", Player.class);
            }
            back.invoke(manager, player);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            player.closeInventory();
        }
    }
}
