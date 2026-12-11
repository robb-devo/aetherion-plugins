package de.aetherion.items.menu.dev;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * DEV feedback without chat (docs/UI_SYSTEM.md: chat belongs to players): a short note under the compass, or the
 * action bar when the pack-drawn HUD cannot draw one. Every reply of the dev menu goes through here; the text keeps
 * its legacy colours ({@code §a} done, {@code §c} failed, {@code §e} heads-up).
 */
final class DevSay {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    private static final TextColor ACCENT = TextColor.color(0x9D86CF);
    private static final TextColor WARN = TextColor.color(0xE05A4F);
    /** Visible characters per note row; longer text wraps at a word. */
    private static final int ROW = 40;
    private static final int MAX_ROWS = 4;
    private static final int TICKS = 80;

    private DevSay() {
    }

    /** One reply; blank or null says nothing. */
    static void tell(Player player, String legacy) {
        if (player == null || legacy == null || legacy.isBlank()) {
            return;
        }
        boolean failed = legacy.startsWith("§c") || legacy.startsWith("§4");
        List<Component> rows = new ArrayList<>();
        for (String line : legacy.split("\n")) {
            for (String row : wrap(line)) {
                if (rows.size() < MAX_ROWS) {
                    rows.add(LEGACY.deserialize(row));
                }
            }
        }
        boolean shown = false;
        try {
            shown = HudNotes.show(player, failed ? BarChrome.Icon.WARN : BarChrome.Icon.STAR,
                    Component.text("DEV"), failed ? WARN : ACCENT, rows, TICKS);
        } catch (RuntimeException | LinkageError ignored) {
            // Core without notes: the action bar below says it
        }
        if (!shown) {
            ActionBarLane.show(player, legacy.replace('\n', ' '));
        }
    }

    /** Splits one line into rows of about {@link #ROW} visible characters, carrying the colour across. */
    static List<String> wrap(String line) {
        List<String> out = new ArrayList<>();
        if (line == null) {
            return out;
        }
        StringBuilder row = new StringBuilder();
        int visible = 0;
        String colour = "";
        for (String word : line.split(" ")) {
            int length = word.replaceAll("§.", "").length();
            if (visible > 0 && visible + 1 + length > ROW) {
                out.add(row.toString());
                row = new StringBuilder(colour);
                visible = 0;
            }
            if (visible > 0) {
                row.append(' ');
                visible++;
            }
            row.append(word);
            visible += length;
            int at = word.lastIndexOf('§');
            if (at >= 0 && at + 1 < word.length()) {
                colour = "§" + word.charAt(at + 1);
            }
        }
        if (row.length() > 0) {
            out.add(row.toString());
        }
        return out;
    }
}
