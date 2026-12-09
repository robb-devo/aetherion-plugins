package de.aetherion.core.api;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A spot a plugin wants on a player's compass without a quest behind it (2026-12-09: the Lullveins' daily hunt, "der
 * Kompass erst ganz am Ende"). The HUD's compass (Items {@code RadarHud}) draws it with the quest mark while the
 * player has no quest target in the same world: a quest always comes first, and there is one mark, not two.
 *
 * <p>One goal per player, held in memory only: who sets it keeps setting it while it holds and clears it when it is
 * reached. A goal in another world than the player's is not drawn. Gone when the player leaves.
 */
public final class CompassGoal {

    private static final Map<UUID, Location> GOALS = new ConcurrentHashMap<>();

    private CompassGoal() {
    }

    /** Puts {@code at} on the player's compass; null takes the goal away. */
    public static void set(Player player, Location at) {
        if (player == null) {
            return;
        }
        if (at == null || at.getWorld() == null) {
            GOALS.remove(player.getUniqueId());
        } else {
            GOALS.put(player.getUniqueId(), at.clone());
        }
    }

    public static void clear(Player player) {
        if (player != null) {
            GOALS.remove(player.getUniqueId());
        }
    }

    public static void forget(UUID playerId) {
        if (playerId != null) {
            GOALS.remove(playerId);
        }
    }

    /** The player's goal if it lies in the world the player is in, else null. */
    public static Location of(Player player) {
        if (player == null) {
            return null;
        }
        Location at = GOALS.get(player.getUniqueId());
        return at != null && player.getWorld().equals(at.getWorld()) ? at.clone() : null;
    }
}
