package de.aetherion.core.api;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the party frames under the status tile (Items {@code PartyPlate}) show besides a member's health: who is down
 * and waits to be raised (a shade in the Deep stands with full health but cannot fight). Held in memory only; the
 * plugin that puts a player down takes them up again.
 */
public final class PartyFrames {

    private static final Set<UUID> DOWN = ConcurrentHashMap.newKeySet();

    private PartyFrames() {
    }

    public static void down(UUID player, boolean down) {
        if (player == null) {
            return;
        }
        if (down) {
            DOWN.add(player);
        } else {
            DOWN.remove(player);
        }
    }

    public static boolean down(UUID player) {
        return player != null && DOWN.contains(player);
    }
}
