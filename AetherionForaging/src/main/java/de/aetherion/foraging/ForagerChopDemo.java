package de.aetherion.foraging;

import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Slow, readable chop tutorial next to the Forager (A-51: aim the fall, no timing bar).
 * Beats are spaced so speech, the lane and the fall never hit at once.
 * <p>
 * Watching is optional: chopping is open from the first tick (people go straight for a tree and only got
 * "watch first" errors), and a chop of the player's own ends the demo.
 */
public final class ForagerChopDemo {

    private static final java.util.Set<UUID> RUNNING = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private ForagerChopDemo() {
    }

    public static boolean isRunning(Player player) {
        return player != null && RUNNING.contains(player.getUniqueId());
    }

    /** Quit mid-demo: drop the running flag; chop stays locked until they finish a demo. */
    public static void releaseOnQuit(Player player) {
        if (player != null) {
            RUNNING.remove(player.getUniqueId());
        }
    }
}
