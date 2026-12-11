package de.aetherion.core.api;

import org.bukkit.entity.Player;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Flight a plugin allows only as a key for a mid-air jump (Foraging's Double Jump: a second press of the jump key in
 * the air reaches the server only as a flight toggle). It is not flight: the stores that carry a player to another
 * server ({@code TransferSnapshotStore}, {@code CharacterStore}) write it as "no flight", so it never travels on as
 * real flight.
 */
public final class FlightLease {

    private static final Set<UUID> LEASED = ConcurrentHashMap.newKeySet();

    private FlightLease() {
    }

    /** {@code player}'s allow-flight is a jump key now. */
    public static void lease(Player player) {
        if (player != null) {
            LEASED.add(player.getUniqueId());
        }
    }

    /** {@code player}'s allow-flight is no longer a jump key. */
    public static void release(Player player) {
        if (player != null) {
            LEASED.remove(player.getUniqueId());
        }
    }

    public static boolean leased(Player player) {
        return player != null && LEASED.contains(player.getUniqueId());
    }

    /** Allow-flight as it should be stored: false while it is only a jump key. */
    public static boolean storedAllowFlight(Player player) {
        return player != null && player.getAllowFlight() && !leased(player);
    }
}
