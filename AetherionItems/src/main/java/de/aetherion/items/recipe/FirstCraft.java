package de.aetherion.items.recipe;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.ActionBarLane;
import de.aetherion.items.AetherionItems;
import de.aetherion.items.model.Rarity;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Making something for the first time pays a little Aetherion EXP, more for a rarer thing (2026-12-05, Robb: "neue
 * sache erstes mal herstellen gibt auch quasi immer etwas exp. nich viel, aber ein kleines bisschen. evt je nach
 * rarity"). Said as a small note under the compass, never in the chat.
 */
public final class FirstCraft {

    private FirstCraft() {
    }

    /** Call when {@code RecipeUnlockService.markCrafted} said "first time" for a recipe the player made themselves. */
    public static void reward(Player player, ItemStack made) {
        AetherionItems plugin = AetherionItems.getInstance();
        if (player == null || made == null || plugin == null || plugin.getSkills() == null) {
            return;
        }
        Rarity rarity = null;
        try {
            rarity = plugin.getItemManager() == null ? null : plugin.getItemManager().getRarity(made);
        } catch (RuntimeException ignored) {
            // a plain item: the smallest amount
        }
        int exp = switch (rarity == null ? Rarity.COMMON : rarity) {
            case COMMON -> 5;
            case UNCOMMON -> 10;
            case RARE -> 20;
            case EPIC -> 35;
            case LEGENDARY -> 60;
            default -> 100;
        };
        plugin.getSkills().addBonusXp(player, exp);
        if (exp < 20) {
            // a common thing: the gain beside the EXP bar says it (2026-12-06, Robb: less at once at the start;
            // on Morningbell a note came up for every plank and stick)
            return;
        }
        boolean german = de.aetherion.core.api.AetherServices.german(player);
        String name = made.hasItemMeta() && made.getItemMeta().hasDisplayName()
                ? made.getItemMeta().getDisplayName()
                : made.getType().name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        String title = german ? "Zum ersten Mal hergestellt" : "Made for the first time";
        String row = "§f" + name + " §8· §b+" + exp + " EXP";
        var legacy = LegacyComponentSerializer.legacySection();
        boolean shown = false;
        try {
            shown = HudNotes.show(player, BarChrome.Icon.ARROW, legacy.deserialize(title), NamedTextColor.AQUA,
                    List.of(legacy.deserialize(row)), 100);
        } catch (LinkageError | RuntimeException ignored) {
            // an older Core: the line over the hotbar below
        }
        if (!shown) {
            ActionBarLane.show(player, "§b" + title + " §8· " + row, 80);
        }
    }
}
