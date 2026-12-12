package de.aetherion.fishing;

import de.aetherion.core.api.ActionBarLane;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudFocus;

import org.bukkit.entity.Player;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The cast under the crosshair (Core {@link HudFocus}), where the eyes already are while the float bobs. The wait
 * is a quiet bar that only rocks (no countdown: the bite is a surprise, the fish under the float is the tell); a
 * nibble flashes it; the approach fills it; the bite turns it into the track with the fish riding on it, the green
 * window and the gold spot; a heavy fish is fought on the same track, the window following the angler's eyes and
 * the grip as the strip under it. The bite's words stand here too, never in the place banner.
 */
final class FishingHud {

    static final String OWNER = "fishing";

    private final Set<UUID> showing = ConcurrentHashMap.newKeySet();

    void waiting(Player player, int ticks, boolean nibble, int streak, String tag) {
        double rock = 0.07d + Math.sin(ticks * 0.16d) * 0.035d;
        post(player, HudFocus.Focus.bar(OWNER, BarChrome.Icon.BOBBER, waitLabel(player, nibble, streak, tag),
                nibble ? 0.3d : rock, nibble ? HudFocus.Tint.READY : HudFocus.Tint.IDLE));
    }

    void approaching(Player player, int ticks, double closeness, boolean ready, int streak) {
        // Bar fills as the biter closes in; a small shimmer keeps it alive while it circles.
        double shimmer = Math.sin(ticks * 0.35d) * 0.04d;
        post(player, HudFocus.Focus.bar(OWNER, BarChrome.Icon.BOBBER, approachLabel(player, ready, streak),
                clamp(Math.max(0.1d, closeness) + shimmer), ready ? HudFocus.Tint.READY : HudFocus.Tint.CALM));
    }

    /**
     * The reel: the green window, the gold sweet spot, the fish as the marker. Hot while it is on the window, red
     * once it slips. {@code word}: the bite's own words for its first moments, or null.
     */
    void striking(Player player, int marker, int zoneStart, int zoneSize, int perfectWidth, boolean hot,
                  boolean slipping, int streak, String word) {
        post(player, strike(strikeLabel(player, marker, zoneStart, zoneSize, perfectWidth, hot, slipping, streak, word),
                marker, zoneStart, zoneSize, perfectWidth, hot, slipping));
    }

    /** The tug: the window follows the eyes, the fish runs, the strip under the track is the grip. */
    void fighting(Player player, int fishCell, int holdFrom, int holdSize, double grip, boolean on, boolean giant,
                  String word, int streak) {
        post(player, fight(fightLabel(player, on, giant, word, streak), fishCell, holdFrom, holdSize, grip, on));
    }

    // ------------------------------------------------------------------ the element's shapes (HUD scenes use them too)

    static HudFocus.Focus strike(String label, int marker, int zoneStart, int zoneSize, int perfectWidth, boolean hot,
                                 boolean slipping) {
        int best = StrikeBar.perfectStart(zoneStart, zoneSize, perfectWidth);
        int bestSize = Math.max(1, Math.min(perfectWidth, zoneSize));
        HudFocus.Tint tint = hot ? HudFocus.Tint.HOT : slipping ? HudFocus.Tint.BAD : HudFocus.Tint.READY;
        return HudFocus.Focus.track(OWNER, BarChrome.Icon.BOBBER, label, StrikeBar.SIZE, zoneStart, zoneSize, marker, tint)
                .best(best, bestSize).markerIcon(BarChrome.Icon.FISH).priority(10);
    }

    static HudFocus.Focus fight(String label, int fishCell, int holdFrom, int holdSize, double grip, boolean on) {
        return HudFocus.Focus.track(OWNER, BarChrome.Icon.BOBBER, label, StrikeBar.SIZE, holdFrom, holdSize, fishCell,
                        on ? HudFocus.Tint.GOOD : HudFocus.Tint.READY)
                .markerIcon(BarChrome.Icon.FISH).time(grip, on ? HudFocus.Tint.GOOD : HudFocus.Tint.WARN).priority(10);
    }

    // ------------------------------------------------------------------ words, English and German

    static String waitLabel(Player player, boolean nibble, int streak, String tag) {
        String body = nibble
                ? Feed.t(player, "§ea nibble… §7wait", "§enur ein Zupfer… §7warten")
                : Feed.t(player, "§3waiting", "§3warten");
        return head(player) + " §8• " + body + StrikeBar.streakTag(streak)
                + (tag == null || tag.isBlank() ? "" : "  §8· " + tag);
    }

    static String approachLabel(Player player, boolean ready, int streak) {
        return head(player) + " §8• " + (ready ? Feed.t(player, "§eready…", "§egleich…")
                : Feed.t(player, "§3something's circling", "§3da kreist etwas")) + StrikeBar.streakTag(streak);
    }

    static String strikeLabel(Player player, int marker, int zoneStart, int zoneSize, int perfectWidth, boolean hot,
                              boolean slipping, int streak, String word) {
        boolean onPerfect = StrikeBar.onPerfect(marker, zoneStart, zoneSize, perfectWidth);
        String now = onPerfect ? Feed.t(player, "§6NOW", "§6JETZT")
                : hot ? Feed.t(player, "§eREEL", "§eEINHOLEN")
                : slipping ? Feed.t(player, "§cslipping", "§crutscht ab")
                : Feed.t(player, "§7reel on green", "§7bei Grün einholen");
        String lead = word != null && !word.isBlank() ? word : Feed.t(player, "§bBite!", "§bBiss!");
        return lead + "  " + now + StrikeBar.streakTag(streak);
    }

    static String fightLabel(Player player, boolean on, boolean giant, String word, int streak) {
        String lead = word != null && !word.isBlank() ? word
                : giant ? Feed.t(player, "§6Something enormous!", "§6Etwas Riesiges!")
                : Feed.t(player, "§9Something heavy!", "§9Etwas Schweres!");
        String now = on ? Feed.t(player, "§aholding · stay on it", "§ahält · dranbleiben")
                : Feed.t(player, "§cfollow it with your eyes", "§cfolg ihm mit dem Blick");
        return lead + "  " + now + StrikeBar.streakTag(streak);
    }

    private static String head(Player player) {
        return Feed.t(player, "§bFishing", "§bAngeln");
    }

    // ------------------------------------------------------------------ up and down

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
