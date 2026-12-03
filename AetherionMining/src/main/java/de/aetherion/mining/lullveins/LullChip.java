package de.aetherion.mining.lullveins;

import org.bukkit.entity.Player;

/**
 * The one small line top right, only in Lullveins (2026-12-03, Robb's playtest plan): the Lull Splinters the player
 * carries and how many of the sixteen finds they have. It sits on the chip under the place plate, drawn by
 * AetherionItems' HUD ({@code PlaceChip}); with an older Items jar, or without the pack-drawn HUD, there is no line
 * and nothing else breaks.
 */
final class LullChip {

    private static boolean missing;

    private LullChip() {
    }

    static void show(Lullveins lv, Player player) {
        if (missing || lv.items() == null || lv.finds() == null) {
            return;
        }
        int splinters = LullItems.count(player, lv.items()::isSplinter);
        int found = Integer.bitCount(lv.finds().mask(player) & 0xffff);
        String line = splinters + "  " + (LullText.de(player) ? "FUNDE " : "FINDS ") + found + "/" + LullFinds.COUNT;
        try {
            de.aetherion.items.hud.PlaceChip.set(player, line);
        } catch (LinkageError older) {
            missing = true;
        }
    }

    static void clear(Player player) {
        if (missing) {
            return;
        }
        try {
            de.aetherion.items.hud.PlaceChip.clear(player);
        } catch (LinkageError older) {
            missing = true;
        }
    }
}
