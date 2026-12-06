package de.aetherion.core.api;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The one line above the hotbar (the ActionBar), shared by every plugin of the network.
 *
 * <p>Post short messages here instead of calling {@code sendActionBar}: a plain call wipes whatever another
 * plugin is showing there and is wiped itself a moment later. A posted line stays for {@code ticks} (refreshed
 * while it lives, then it fades out like a vanilla one); a newer line replaces it unless the shown one has a
 * higher priority and is still alive. AetherionItems paints the lane (and, on the classic HUD, its HP readout
 * with it); without that painter a post goes out as a plain ActionBar, exactly as before.
 *
 * <p>Timing moments do not belong here but under the crosshair ({@link HudFocus}); bars at the top go through
 * {@link HudTop}.
 */
public final class ActionBarLane {

    /** Roughly a vanilla ActionBar's life (60 ticks, the last 20 fading). */
    public static final int DEFAULT_TICKS = 50;
    /** The client holds an ActionBar 40 ticks after the last packet before it starts to fade it. */
    public static final int CLIENT_HOLD_TICKS = 40;

    /** Repaints one player's ActionBar from {@link #line(Player)} plus its own HUD. */
    public interface Painter {
        void paint(Player player);

        /** Only the line changed: repaint the ActionBar (a painter whose HUD rides elsewhere skips the rest). */
        default void paintLine(Player player) {
            paint(player);
        }
    }

    /**
     * {@code since} is the tick this message came up; {@code shape} is its text without the numbers, so a count that
     * runs ("Ore 3/10", "Ore 4/10") is one message that updates, not a new one each time.
     */
    private record Line(Component text, long untilTick, int priority, long since, String shape) {
    }

    /** A message that came while another one had not had its time yet: it waits, the newest one wins. */
    private record Waiting(Component text, int ticks, int priority, long posted, String shape) {
    }

    /**
     * Robb 2026-12-06 (fourth run): the line "dreht durch", one message after the other. A message now stays at
     * least this long before another one of the same rank may take its place (a higher rank still cuts in at once,
     * and a message that only counts up replaces itself freely).
     */
    public static final int MIN_HOLD_TICKS = 30;
    /** A waiting message older than this is not worth telling any more. */
    private static final int STALE_TICKS = 100;

    private static final Map<UUID, Line> LINES = new ConcurrentHashMap<>();
    private static final Map<UUID, Waiting> WAITING = new ConcurrentHashMap<>();
    /** Players whose line was taken down on purpose: the painter blanks the ActionBar once. */
    private static final Set<UUID> CLEARED = ConcurrentHashMap.newKeySet();
    private static volatile Painter painter;

    private ActionBarLane() {
    }

    public static void register(Painter owner) {
        painter = owner;
    }

    public static void unregister(Painter owner) {
        if (painter == owner) {
            painter = null;
            LINES.clear();
            WAITING.clear();
            CLEARED.clear();
        }
    }

    public static void show(Player player, Component text) {
        show(player, text, DEFAULT_TICKS, 0);
    }

    /** Post (or replace) this player's line for {@code ticks}. An empty component clears it. */
    public static void show(Player player, Component text, int ticks) {
        show(player, text, ticks, 0);
    }

    /**
     * As {@link #show(Player, Component, int)}; a line with a higher {@code priority} is not replaced by a lower one
     * while it lives (a tutorial instruction over a "+5 coins").
     */
    public static void show(Player player, Component text, int ticks, int priority) {
        if (player == null) {
            return;
        }
        if (blank(text)) {
            clear(player);
            return;
        }
        Painter owner = painter;
        if (owner == null) {
            player.sendActionBar(text);
            return;
        }
        UUID id = player.getUniqueId();
        long now = Bukkit.getCurrentTick();
        Line shown = LINES.get(id);
        boolean live = shown != null && shown.untilTick() > now;
        if (live && shown.priority() > priority) {
            return;
        }
        String shape = shape(text);
        long since = now;
        if (live && shown.shape().equals(shape)) {
            since = shown.since();
        } else if (live && shown.priority() == priority && now - shown.since() < MIN_HOLD_TICKS) {
            WAITING.put(id, new Waiting(text, Math.max(1, ticks), priority, now, shape));
            return;
        }
        WAITING.remove(id);
        LINES.put(id, new Line(text, now + Math.max(1, ticks), priority, since, shape));
        CLEARED.remove(id);
        paint(owner, player, text);
    }

    /** The text without colours and digits: what kind of message it is. */
    private static String shape(Component text) {
        String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(text);
        StringBuilder out = new StringBuilder(plain.length());
        for (int i = 0; i < plain.length(); i++) {
            char c = plain.charAt(i);
            if (!Character.isDigit(c)) {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** Brings the waiting message up once the shown one has had its time (or is gone). */
    private static Line promote(UUID id, Line shown, long now) {
        Waiting next = WAITING.get(id);
        if (next == null) {
            return shown;
        }
        boolean live = shown != null && shown.untilTick() > now;
        if (live && now - shown.since() < MIN_HOLD_TICKS) {
            return shown;
        }
        WAITING.remove(id, next);
        if (now - next.posted() > STALE_TICKS || live && shown.priority() > next.priority()) {
            return shown;
        }
        Line line = new Line(next.text(), now + next.ticks(), next.priority(), now, next.shape());
        LINES.put(id, line);
        return line;
    }

    /** A {@code §}-coded line. */
    public static void show(Player player, String legacy) {
        show(player, legacy(legacy), DEFAULT_TICKS, 0);
    }

    public static void show(Player player, String legacy, int ticks) {
        show(player, legacy(legacy), ticks, 0);
    }

    /** Take this player's line down now (the HUD stays). */
    public static void clear(Player player) {
        if (player == null) {
            return;
        }
        Painter owner = painter;
        if (owner == null) {
            player.sendActionBar(Component.empty());
            return;
        }
        UUID id = player.getUniqueId();
        WAITING.remove(id);
        if (LINES.remove(id) == null) {
            return;
        }
        CLEARED.add(id);
        paint(owner, player, Component.empty());
    }

    /** The live line for a painter, or {@code null} once it ran out or was cleared. */
    public static Component line(Player player) {
        if (player == null) {
            return null;
        }
        UUID id = player.getUniqueId();
        long now = Bukkit.getCurrentTick();
        Line line = promote(id, LINES.get(id), now);
        if (line == null) {
            return null;
        }
        if (now >= line.untilTick()) {
            LINES.remove(id, line);
            return null;
        }
        return line.text();
    }

    /** Ticks since the live message came up (0 without one): a painter that draws it lets it come in softly. */
    public static int age(Player player) {
        Line line = player == null ? null : LINES.get(player.getUniqueId());
        if (line == null) {
            return 0;
        }
        return (int) Math.max(0L, Bukkit.getCurrentTick() - line.since());
    }

    /** Ticks the live line has left (0 without one). The painter stops refreshing it once the client can fade it. */
    public static int left(Player player) {
        Line line = player == null ? null : LINES.get(player.getUniqueId());
        if (line == null) {
            return 0;
        }
        return (int) Math.max(0L, line.untilTick() - Bukkit.getCurrentTick());
    }

    /** True once after {@link #clear}: the painter blanks the ActionBar (a line that ran out just fades). */
    public static boolean takeCleared(Player player) {
        return player != null && CLEARED.remove(player.getUniqueId());
    }

    public static void forget(UUID playerId) {
        if (playerId != null) {
            LINES.remove(playerId);
            WAITING.remove(playerId);
            CLEARED.remove(playerId);
        }
    }

    private static void paint(Painter owner, Player player, Component text) {
        try {
            owner.paintLine(player);
        } catch (RuntimeException ex) {
            // A broken HUD must not take the caller's loop down with it.
            player.sendActionBar(text);
        }
    }

    private static Component legacy(String text) {
        return text == null || text.isEmpty() ? Component.empty()
                : LegacyComponentSerializer.legacySection().deserialize(text);
    }

    private static boolean blank(Component text) {
        return text == null
                || text instanceof TextComponent plain && plain.content().isEmpty() && plain.children().isEmpty();
    }
}
