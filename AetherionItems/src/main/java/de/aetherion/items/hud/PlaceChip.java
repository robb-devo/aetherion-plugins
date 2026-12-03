package de.aetherion.items.hud;

import de.aetherion.items.combat.HudGlyphs;

import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One small line on the chip under the place plate, top right, for a place that has two numbers worth a glance
 * (2026-12-03, Robb's playtest plan: "eine kleine Zeile oben rechts, nur in den Lullveins: Splitter und Fundstücke.
 * Sonst nichts, das Feld bleibt leer"). The place's own plugin sets it while the player is there and clears it when
 * they leave; the forage weather, which uses the same chip, wins where both would show.
 *
 * <p>The text is written in the HUD's pixel alphabet (capitals, digits, {@code .,:!'?/+-%()}); anything else is
 * dropped by {@link HudGlyphs#label}.
 */
public final class PlaceChip {

    private static final Map<UUID, String> LINES = new ConcurrentHashMap<>();

    private PlaceChip() {
    }

    /** Shows {@code text} on the chip for this player until {@link #clear}; null or blank clears it. */
    public static void set(Player player, String text) {
        if (player == null) {
            return;
        }
        String label = text == null ? "" : HudGlyphs.label(text);
        if (label.isEmpty()) {
            LINES.remove(player.getUniqueId());
        } else {
            LINES.put(player.getUniqueId(), label);
        }
    }

    public static void clear(Player player) {
        if (player != null) {
            LINES.remove(player.getUniqueId());
        }
    }

    public static void forget(UUID playerId) {
        if (playerId != null) {
            LINES.remove(playerId);
        }
    }

    /** The line for this player, or "" when there is none. */
    static String of(Player player) {
        String line = player == null ? null : LINES.get(player.getUniqueId());
        return line == null ? "" : line;
    }
}
