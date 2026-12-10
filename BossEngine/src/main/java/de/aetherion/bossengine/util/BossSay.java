package de.aetherion.bossengine.util;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudNotes;
import de.aetherion.core.api.Spoken;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * What a boss fight tells the players near it, on our own displays and never in the chat (the chat is for players):
 * narration ("the Bridge Troll charges the crossing") as a small note under the compass, a boss's own words on the
 * caption plate, a result (damage ranking, loot) as one note with rows. Where the HUD cannot draw a note the line
 * goes to the action bar. Nothing here reaches players who are not at the fight.
 */
public final class BossSay {

    private static final TextColor ACCENT = TextColor.color(0xE0503C);

    private BossSay() {
    }

    /** Narration about {@code boss} for one player; {@code line} may carry {@code &} colour codes. */
    public static void note(Player player, String boss, String line) {
        note(player, BarChrome.Icon.SKULL, boss, List.of(line == null ? "" : line), 90);
    }

    /** One note with a title and rows ({@code &} colour codes allowed). */
    public static void note(Player player, BarChrome.Icon icon, String title, List<String> rows, int ticks) {
        if (player == null || !player.isOnline()) {
            return;
        }
        String head = title == null || title.isBlank() ? "" : title;
        List<Component> body = new ArrayList<>();
        for (String row : rows) {
            String text = trimmed(row, head);
            if (!text.isBlank()) {
                body.add(TextUtil.component(text));
            }
        }
        Component top = head.isBlank() ? (body.isEmpty() ? Component.empty() : body.remove(0)) : TextUtil.component(head);
        if (HudNotes.show(player, icon, top, ACCENT, body, ticks)) {
            return;
        }
        Component bar = top;
        if (!body.isEmpty()) {
            bar = bar.append(Component.text("  ", NamedTextColor.DARK_GRAY)).append(body.get(0));
        }
        ActionBarLane.show(player, bar, Math.min(80, ticks));
    }

    /**
     * A boss's own words, or a line of the fight's telling, for one player: on the caption plate, in the player's
     * language (BossTitlesDe), never in the chat.
     */
    public static void said(Player player, String legacy) {
        if (player == null || !player.isOnline() || legacy == null || legacy.isBlank()) {
            return;
        }
        Spoken.line(player, TextUtil.color(BossTitlesDe.line(player, legacy)));
    }

    /**
     * A short answer to something the player just did (a click that does nothing yet): over the hotbar, in the
     * player's language, never in the chat. {@code de} may be null (then the line is looked up or stays as it is).
     */
    public static void hint(Player player, String en, String de) {
        if (player == null || !player.isOnline()) {
            return;
        }
        String line = de != null && BossTitlesDe.german(player) ? de : BossTitlesDe.line(player, en);
        ActionBarLane.show(player, TextUtil.component(line), 60);
    }

    /** {@link #note(Player, String, String)} with a German line for players who read German. */
    public static void note(Player player, String title, String en, String de) {
        note(player, title, de != null && BossTitlesDe.german(player) ? de : en);
    }

    /** {@link #said} with a German line of its own (a line with a name in it has no entry in the table). */
    public static void said(Player player, String en, String de) {
        if (player == null || !player.isOnline()) {
            return;
        }
        Spoken.line(player, TextUtil.color(de != null && BossTitlesDe.german(player) ? de : BossTitlesDe.line(player, en)));
    }

    /** Narration for everybody within {@code reach} blocks of {@code at}. */
    public static void near(Location at, double reach, String boss, String line) {
        if (at == null || at.getWorld() == null || line == null || line.isBlank()) {
            return;
        }
        double sq = reach * reach;
        for (Player player : at.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(at) <= sq) {
                note(player, boss, BossTitlesDe.line(player, line));
            }
        }
    }

    /** The boss itself speaks ("name: line" in the old chat form): the caption plate, for everybody near. */
    public static void spoken(Location at, double reach, String legacy) {
        if (at == null || at.getWorld() == null || legacy == null || legacy.isBlank()) {
            return;
        }
        String line = TextUtil.color(legacy);
        double sq = reach * reach;
        for (Player player : at.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(at) <= sq) {
                Spoken.line(player, line);
            }
        }
    }

    /** A narration line that starts with the boss's own name does not say it twice under a title that has it. */
    private static String trimmed(String row, String head) {
        if (row == null) {
            return "";
        }
        String plainHead = TextUtil.plain(head).trim();
        String plainRow = TextUtil.plain(row).trim();
        if (plainHead.isEmpty() || !plainRow.startsWith(plainHead) || plainRow.length() <= plainHead.length()) {
            return row;
        }
        String rest = plainRow.substring(plainHead.length()).trim();
        if (rest.isEmpty()) {
            return row;
        }
        return "&7" + Character.toUpperCase(rest.charAt(0)) + rest.substring(1);
    }
}
