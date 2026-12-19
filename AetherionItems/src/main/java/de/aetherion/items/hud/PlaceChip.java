package de.aetherion.items.hud;

import de.aetherion.items.combat.HudGlyphs;

import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.concurrent.CopyOnWriteArrayList;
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

    /** Lines a plugin works out while the player stands somewhere (the Borderlands' essence); the first non-blank wins. */
    private static final java.util.List<Function<Player, String>> SOURCES = new CopyOnWriteArrayList<>();

    private PlaceChip() {
    }

    /** Adds a source of a chip line; it is asked on every HUD repaint, so keep it cheap. */
    public static void source(Function<Player, String> source) {
        if (source != null) {
            SOURCES.add(source);
        }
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
        if (line != null) {
            return line;
        }
        for (Function<Player, String> source : SOURCES) {
            String text = null;
            try {
                text = source.apply(player);
            } catch (RuntimeException ignored) {
                // a source must never break the HUD
            }
            String label = text == null ? "" : HudGlyphs.label(text);
            if (!label.isEmpty()) {
                return label;
            }
        }
        return "";
    }
}
