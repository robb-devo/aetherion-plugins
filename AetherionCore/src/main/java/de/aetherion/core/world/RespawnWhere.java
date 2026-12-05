package de.aetherion.core.world;

import de.aetherion.core.api.AetherServices;
import de.aetherion.core.api.FarmAccess;
import de.aetherion.core.api.FishAccess;
import de.aetherion.core.api.MiningAccess;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerRespawnEvent;

/**
 * A death brings a player back to the place they were in, not to the capital (Robb 2026-12-04: "jeder tod bringt
 * dich da hin, wo du zuletzt warst. bsp mining island, man stirbt, man spawnt dort wieder").
 *
 * <p>The skill isles answer for themselves: the Mining Isle names the lift stop one died at or just above (the
 * landing on the rim), the Farming and Fishing isles their landing. Everywhere else nothing changes here: the Hub's
 * chosen spawn, the Lullveins, dungeons and arenas keep their own rule. Runs last, so an isle wins over the Hub.
 */
public final class RespawnWhere implements Listener {

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Location died = player.getLastDeathLocation();
        if (died == null || died.getWorld() == null || !died.getWorld().equals(player.getWorld())) {
            return;
        }
        Location back = null;
        try {
            back = where(player, died);
        } catch (LinkageError | RuntimeException older) {
            // an older module that does not answer: the rule below this one stands
        }
        if (back != null && back.getWorld() != null) {
            event.setRespawnLocation(back);
        }
    }

    private static Location where(Player player, Location died) {
        MiningAccess mining = AetherServices.mining();
        if (mining != null) {
            Location spot = mining.respawnSpot(player, died);
            if (spot != null) {
                return spot;
            }
        }
        FarmAccess farm = AetherServices.farming();
        if (farm != null && farm.onFarmIsle(died)) {
            Location spot = farm.devSpots().get("Landing");
            if (spot != null) {
                return spot.clone();
            }
        }
        FishAccess fish = AetherServices.fishing();
        if (fish != null && fish.onFishIsle(died)) {
            Location spot = fish.devSpots().get("Landing");
            if (spot != null) {
                return spot.clone();
            }
        }
        return null;
    }
}
