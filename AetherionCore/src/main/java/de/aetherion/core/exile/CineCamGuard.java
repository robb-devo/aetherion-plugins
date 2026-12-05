package de.aetherion.core.exile;

import com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * While a film holds a player on its lens ({@link CineCam#holding()}), nothing takes the camera away: not the
 * sneak key (vanilla drops a spectated entity on sneak), not a game mode another plugin sets for a tick. Until
 * 2026-12-05 only the Exile's films had such a guard; the Morningbell films and the mainland boat film let go and
 * took the lens back a tick later, which shows as a flicker. A film that has stopped holding (ended, removed,
 * broken) never traps anybody: the guard only acts while {@code hold()} is being called.
 */
public final class CineCamGuard implements Listener {

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onStopSpectating(PlayerStopSpectatingEntityEvent event) {
        CineCam cam = CineCam.of(event.getPlayer());
        if (cam == null || !cam.holding() || CineCam.rebinding(event.getPlayer())) {
            return;
        }
        if (event.getSpectatorTarget() != null
                && event.getSpectatorTarget().getUniqueId().equals(cam.entity().getUniqueId())) {
            event.setCancelled(true);
        }
    }
}
