package de.aetherion.core.api;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Short notes under the compass, top right (2026-12-02, Robb: the small info popups, such as "ring the bell" on the
 * first morning, came in the middle of the screen and ran into the talk there; "wirklich nur so subtile kleine
 * pop-up infos rein. Große Sachen weiterhin über die Mitte", and they should pulse once or be clearly visible for a
 * moment, like the highlights inside the menus).
 *
 * <p>A note is a step done or something new: a mark, a bold title in the note's colour and a few rows. The pack-drawn
 * HUD (AetherionItems) draws the live ones above the cards under the compass, newest first: it comes in with one
 * pulse of light, a strip under it runs down while it stays, and it dims before it goes. The bar at the top stays the
 * one lasting display of what to do; big moments (dialogs, quest done, a fight) stay in the middle.
 *
 * <p>Without the pack-drawn HUD ({@link HudCanvas#draws} false) {@link #show} returns false: then say it the old way.
 */
public final class HudNotes {

    /** At most this many at once; a new one pushes the oldest out. */
    public static final int MAX = 2;

    /** One note as the HUD draws it. {@code icon} may be null; {@code rows} are body lines (colours inside). */
    public record Note(BarChrome.Icon icon, Component title, TextColor accent, List<Component> rows, long born,
                       long until) {

        /** 1 when it has just come, 0 when it goes. */
        public float left(long tick) {
            long span = Math.max(1L, until - born);
            return Math.max(0f, Math.min(1f, (until - tick) / (float) span));
        }
    }

    private static final Map<UUID, Deque<Note>> NOTES = new ConcurrentHashMap<>();

    private HudNotes() {
    }

    /**
     * Shows a note under the compass for {@code ticks}. False when the HUD cannot draw it for this player (classic
     * HUD, pack off): nothing was shown, say it the old way.
     */
    public static boolean show(Player player, BarChrome.Icon icon, Component title, TextColor accent,
                               List<Component> rows, int ticks) {
        if (player == null || title == null || !HudCanvas.draws(player)) {
            return false;
        }
        long now = Bukkit.getCurrentTick();
        Note note = new Note(icon, title, accent, rows == null ? List.of() : List.copyOf(rows), now,
                now + Math.max(20, ticks));
        Deque<Note> list = NOTES.computeIfAbsent(player.getUniqueId(), id -> new ArrayDeque<>());
        synchronized (list) {
            list.addFirst(note);
            while (list.size() > MAX) {
                list.removeLast();
            }
        }
        HudCanvas.repaint(player);
        return true;
    }

    /** The notes still up for this player, newest first. */
    public static List<Note> live(Player player) {
        Deque<Note> list = player == null ? null : NOTES.get(player.getUniqueId());
        if (list == null) {
            return List.of();
        }
        long now = Bukkit.getCurrentTick();
        synchronized (list) {
            list.removeIf(n -> n.until() <= now);
            if (list.isEmpty()) {
                NOTES.remove(player.getUniqueId(), list);
                return List.of();
            }
            return new ArrayList<>(list);
        }
    }

    /** True while this player has a note up. */
    public static boolean any(Player player) {
        return !live(player).isEmpty();
    }

    /** The player left: nothing of theirs stays. */
    public static void forget(UUID playerId) {
        if (playerId != null) {
            NOTES.remove(playerId);
        }
    }
}
