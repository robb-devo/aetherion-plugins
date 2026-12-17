package de.aetherion.quests.ui;

import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.Spoken;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Quest status and hints as a note under the compass, top right (2026-12-17, the standing rule from Robb's walk of the
 * new main island: NPC talk, quest status and hints never in the chat, never as a vanilla title, never over the
 * hotbar). Texts come in as legacy strings, the way the quest code writes them; blank rows are left out.
 */
public final class QuestNote {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();

    private QuestNote() {
    }

    /** Shows a note; false when the HUD cannot draw it for this player (classic HUD, pack off) and nothing showed. */
    public static boolean show(Player player, BarChrome.Icon icon, String title, TextColor accent, List<String> rows,
                               int ticks) {
        if (player == null || title == null) {
            return false;
        }
        try {
            return HudNotes.show(player, icon, LEGACY.deserialize(title), accent, components(rows), ticks);
        } catch (LinkageError | RuntimeException ex) {
            return false; // an older Core: say it the old way
        }
    }

    /** A running note (a meter, a wait) rewritten in place under one key; false when nothing showed. */
    public static boolean tally(Player player, String key, BarChrome.Icon icon, String title, TextColor accent,
                                List<String> rows, int ticks) {
        if (player == null || key == null || title == null) {
            return false;
        }
        try {
            return HudNotes.tally(player, key, icon, LEGACY.deserialize(title), accent, components(rows), ticks);
        } catch (LinkageError | RuntimeException ex) {
            return false;
        }
    }

    /**
     * The note, or only when the HUD cannot draw it the old caption lines ({@link Spoken}, one after the other),
     * never the chat.
     */
    public static void showOr(Player player, BarChrome.Icon icon, String title, TextColor accent, List<String> rows,
                              int ticks, List<String> caption) {
        if (show(player, icon, title, accent, rows, ticks) || player == null || caption == null) {
            return;
        }
        for (String line : caption) {
            if (line != null && !line.isBlank()) {
                Spoken.line(player, line);
            }
        }
    }

    /** How long a note with this many body rows stays: a base plus a beat per row past the first. */
    public static int ticksFor(int base, int rows) {
        return Math.max(20, base) + 40 * Math.max(0, rows - 1);
    }

    static List<Component> components(List<String> rows) {
        List<Component> out = new ArrayList<>();
        if (rows != null) {
            for (String row : rows) {
                if (row != null && !row.isBlank()) {
                    out.add(LEGACY.deserialize(row));
                }
            }
        }
        return out;
    }
}
