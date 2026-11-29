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

    private record Line(Component text, long untilTick, int priority) {
    }

    private static final Map<UUID, Line> LINES = new ConcurrentHashMap<>();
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
        if (shown != null && shown.priority() > priority && shown.untilTick() > now) {
            return;
        }
        LINES.put(id, new Line(text, now + Math.max(1, ticks), priority));
        CLEARED.remove(id);
        paint(owner, player, text);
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
        Line line = LINES.get(player.getUniqueId());
        if (line == null) {
            return null;
        }
        if (Bukkit.getCurrentTick() >= line.untilTick()) {
            LINES.remove(player.getUniqueId(), line);
            return null;
        }
        return line.text();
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
