package de.aetherion.fishing;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * What just happened to the angler goes to the Feed (the left column, Core {@link HudNotes}): a catch, a weight, a
 * first catch, a trophy, a streak. Never chat, never the place banner. Where the pack HUD is not up the title
 * falls back to the Lane over the hotbar, so nothing is lost and nothing lands in chat.
 */
public final class Feed {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    public static final int TICKS = 90;
    public static final int LONG_TICKS = 140;

    private Feed() {
    }

    /** The player's language: English unless they chose German. */
    public static String t(Player player, String en, String de) {
        try {
            return player != null && AetherServices.german(player) ? de : en;
        } catch (LinkageError | RuntimeException older) {
            return en;
        }
    }

    /** A note with legacy-coloured title and rows (null and blank rows are skipped). */
    public static void note(Player player, BarChrome.Icon icon, TextColor accent, int ticks, String title, String... rows) {
        if (player == null || title == null) {
            return;
        }
        if (!shown(player, null, icon, accent, ticks, title, rows)) {
            ActionBarLane.show(player, LEGACY.deserialize(title));
        }
    }

    /**
     * A running note: the same {@code key} rewrites the note that is up instead of stacking a new one (the catch
     * line, every few seconds).
     */
    public static void tally(Player player, String key, BarChrome.Icon icon, TextColor accent, int ticks, String title,
                             String... rows) {
        if (player == null || title == null) {
            return;
        }
        if (!shown(player, key, icon, accent, ticks, title, rows)) {
            ActionBarLane.show(player, LEGACY.deserialize(title));
        }
    }

    private static boolean shown(Player player, String key, BarChrome.Icon icon, TextColor accent, int ticks,
                                 String title, String... rows) {
        List<Component> body = new ArrayList<>();
        if (rows != null) {
            for (String row : rows) {
                if (row != null && !row.isBlank()) {
                    body.add(LEGACY.deserialize(row));
                }
            }
        }
        TextColor tone = accent == null ? NamedTextColor.AQUA : accent;
        BarChrome.Icon mark = icon == null ? BarChrome.Icon.FISH : icon;
        try {
            return key == null
                    ? HudNotes.show(player, mark, LEGACY.deserialize(title), tone, body, ticks)
                    : HudNotes.tally(player, key, mark, LEGACY.deserialize(title), tone, body, ticks);
        } catch (LinkageError older) {
            return false;
        }
    }
}
