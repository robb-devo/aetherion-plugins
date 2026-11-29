package de.aetherion.fishing;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudFocus;

import org.bukkit.entity.Player;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The cast under the crosshair (Core {@link HudFocus}), where the eyes already are while the float bobs: the wait
 * fills a notched bar, the approach fills it gold once it's ready, and the strike is a timing track with the green
 * window, the gold sweet spot and the marker. These used to be a boss bar at the top that pushed the quest bar
 * aside; the top now keeps its one bar.
 */
final class FishingHud {

    static final String OWNER = "fishing";

    private final Set<UUID> showing = ConcurrentHashMap.newKeySet();

    void waiting(Player player, double progress, int remainingTicks, int streak, String tag) {
        post(player, HudFocus.Focus.bar(OWNER, BarChrome.Icon.BOBBER, StrikeBar.waitTitle(remainingTicks, streak, tag),
                clamp(progress), HudFocus.Tint.CALM).notches(20));
    }

    void approaching(Player player, int ticks, double closeness, boolean ready, int streak) {
        // Bar fills as the biter closes in; a small shimmer keeps it alive while it circles.
        double shimmer = Math.sin(ticks * 0.35d) * 0.04d;
        post(player, HudFocus.Focus.bar(OWNER, BarChrome.Icon.BOBBER, StrikeBar.approachTitle(ready, streak),
                clamp(closeness + shimmer), ready ? HudFocus.Tint.READY : HudFocus.Tint.CALM));
    }

    void striking(Player player, int marker, int zoneStart, int zoneSize, int perfectWidth, boolean hot, int streak) {
        striking(player, marker, zoneStart, zoneSize, perfectWidth, hot, false, streak);
    }

    /** The green window, the gold sweet spot, the marker: hot while it is on the window, red once it slips. */
    void striking(Player player, int marker, int zoneStart, int zoneSize, int perfectWidth, boolean hot,
                  boolean slipping, int streak) {
        int best = StrikeBar.perfectStart(zoneStart, zoneSize, perfectWidth);
        int bestSize = Math.max(1, Math.min(perfectWidth, zoneSize));
        HudFocus.Tint tint = hot ? HudFocus.Tint.HOT : slipping ? HudFocus.Tint.BAD : HudFocus.Tint.READY;
        post(player, HudFocus.Focus.track(OWNER, BarChrome.Icon.BOBBER,
                        StrikeBar.strikeLine(marker, zoneStart, zoneSize, perfectWidth, hot, slipping, streak),
                        StrikeBar.SIZE, zoneStart, zoneSize, marker, tint)
                .best(best, bestSize).priority(10));
    }

    /** Take the element down and wipe any stale cast line from the action bar. */
    void hide(Player player) {
        if (player == null) {
            return;
        }
        hide(player.getUniqueId());
        ActionBarLane.clear(player);
    }

    /** Take the element down only — the caller is about to write its own result line. */
    void hideBarOnly(Player player) {
        if (player != null) {
            hide(player.getUniqueId());
        }
    }

    void hide(UUID playerId) {
        if (playerId != null && showing.remove(playerId)) {
            HudFocus.clear(playerId, OWNER);
        }
    }

    void hideAll() {
        for (UUID id : showing.toArray(UUID[]::new)) {
            hide(id);
        }
    }

    private void post(Player player, HudFocus.Focus focus) {
        if (player == null || !player.isOnline()) {
            return;
        }
        showing.add(player.getUniqueId());
        HudFocus.show(player, focus);
    }

    private static double clamp(double value) {
        if (Double.isNaN(value)) {
            return 0.0d;
        }
        return Math.max(0.0d, Math.min(1.0d, value));
    }
}
