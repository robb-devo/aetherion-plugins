package de.aetherion.foraging;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.BarChrome;
import de.aetherion.core.api.HudFocus;

import org.bukkit.entity.Player;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The fell under the crosshair (Core {@link HudFocus}): a framed bar with one notch per hit the trunk needs, gold
 * while the glowing spot is lit, the line of what to do under it. It used to be a boss bar at the top, stacked on
 * whatever was up there (on the tutorial isle: right under the island's own progress bar); the top now keeps
 * that one bar, and the fell sits where the eyes are anyway.
 */
final class ForagingHud {

    static final String OWNER = "fell";

    private final Set<UUID> showing = ConcurrentHashMap.newKeySet();

    /** A fell in progress: how deep the notch is, and whether the gold spot is lit right now. */
    void aiming(Player player, FellAim aim, int streak, AxeRhythm rhythm) {
        boolean german = AetherServices.german(player);
        boolean glow = aim.glowing();
        // the strip is the notch; while a rhythm tier lasts it takes the tier's colour and the line names the tier
        HudFocus.Tint plain = glow ? HudFocus.Tint.READY : HudFocus.Tint.GOOD;
        post(player, HudFocus.Focus.bar(OWNER, BarChrome.Icon.AXE,
                ForagingStrike.notchLine(german, aim.hits(), aim.hitsNeeded, glow, streak)
                        + (rhythm == null || glow ? "" : rhythm.tag(player, german)),
                aim.progress(), rhythm == null || glow ? plain : rhythm.tint(player, plain)).notches(aim.hitsNeeded));
    }

    /** Tutorial: the Forager cuts a notch — same bar, driven by the demo. */
    void demo(Player player, int hits, int needed) {
        boolean german = AetherServices.german(player);
        post(player, HudFocus.Focus.bar(OWNER, BarChrome.Icon.AXE,
                ForagingStrike.notchLine(german, hits, needed, false, 0), Math.min(1.0d, hits / (double) needed),
                HudFocus.Tint.GOOD).notches(needed));
    }

    /** Look preview: an axe on a living trunk, before the first hit. */
    void preview(Player player, int streak) {
        post(player, HudFocus.Focus.bar(OWNER, BarChrome.Icon.AXE,
                ForagingStrike.previewTitle(AetherServices.german(player), streak), 0.0d, HudFocus.Tint.IDLE));
    }

    void previewCooling(Player player, long secondsLeft) {
        post(player, HudFocus.Focus.bar(OWNER, BarChrome.Icon.AXE,
                ForagingStrike.coolingTitle(AetherServices.german(player), secondsLeft), 0.0d, HudFocus.Tint.BAD));
    }

    void hide(Player player) {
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
        // 2026-12-06 (Robb: the mine's rhythm strip is "subtil und clean", use that for foraging): the fell is the
        // same slim strip under the crosshair now, with a mark for every hit the trunk needs
        try {
            HudFocus.slim(OWNER);
        } catch (LinkageError older) {
            // an older Core draws the full element
        }
        showing.add(player.getUniqueId());
        HudFocus.show(player, focus);
    }
}
