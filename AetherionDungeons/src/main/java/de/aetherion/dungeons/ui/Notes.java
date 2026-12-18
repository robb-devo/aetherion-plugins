package de.aetherion.dungeons.ui;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** What just happened, on the Feed (left); a short line for the hand on the Lane. Never chat, never a title. */
public final class Notes {

    public static final TextColor GOLD = TextColor.color(0xE8C15A);
    public static final TextColor PALE = TextColor.color(0xD8D2C4);
    public static final TextColor RED = TextColor.color(0xD9675A);

    private Notes() {
    }

    /** Legacy text; "§x§r§r§g§g§b§b" hex colours too (the gate titles' gradients). */
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder().character('§')
            .hexColors().useUnusualXRepeatedCharacterHexFormat().build();

    public static Component text(String legacy) {
        return LEGACY.deserialize(legacy == null ? "" : legacy);
    }

    public static void feed(Player player, BarChrome.Icon icon, String title, TextColor accent, List<String> rows,
                            int ticks) {
        if (player == null || !player.isOnline()) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        for (String row : rows) {
            if (lines.size() < HudNotes.BODY_LINES) {
                lines.add(text(row));
            }
        }
        if (!HudNotes.show(player, icon, text(title).color(accent), accent, lines, ticks)) {
            lane(player, title + (rows.isEmpty() ? "" : " §7· " + rows.get(0)));
        }
    }

    public static void lane(Player player, String legacy) {
        if (player != null && player.isOnline()) {
            ActionBarLane.show(player, text(legacy), ActionBarLane.DEFAULT_TICKS);
        }
    }
}
