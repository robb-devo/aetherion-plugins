package de.aetherion.core.api;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/**
 * Minimal boss spawn surface for dungeons and other soft dependents.
 * Implemented by BossEngine; prefer this over reflection bridges.
 */
public interface BossSpawnAccess {

    boolean spawn(String templateId, Location location, Player initiator);

    /**
     * Sandbox / test spawn: ignores global max-instance caps from live world bosses.
     */
    default boolean spawnSandbox(String templateId, Location location, Player initiator) {
        return spawn(templateId, location, initiator);
    }

    void despawnInWorld(World world);

    void tagCompactHearths(Entity entity);

    /**
     * Walk a player (with their party, where the fight supports it) into a boss that keeps its own world:
     * {@code "helios"} (Herald + Requiem instance), {@code "world_eater"} (the Last Seed site).
     *
     * @return {@code "ok"} or a short reason key ({@code "disabled"}, {@code "full"}, {@code "not-built"},
     *         {@code "cooldown:<s>"}, {@code "unsupported"} …)
     */
    default String enterArena(Player player, String arena) {
        return "unsupported";
    }

    /**
     * The rite before a boss stands: its own staging on {@code at} for {@code ticks} ticks (what the altar shows
     * while its countdown runs). The boss spawned on the same spot afterwards takes the set over.
     *
     * @return a handle that stops the staging early, or null when this boss has none
     */
    default Runnable prelude(String templateId, Location at, int ticks) {
        return null;
    }

    /**
     * A latecomer joins a fight that is already running (summoning rules 2026-12-10: who comes late joins for free,
     * nothing is paid twice). Seraphine's stage hangs in the sky: the threads haul the player up to it.
     *
     * @return {@code "ok"}, {@code "wait"} (the fight is not ready to take anyone yet), {@code "none"} (no such
     *         fight runs) or {@code "unsupported"}
     */
    default String join(Player player, String templateId) {
        return "unsupported";
    }

    /** True while a boss of this template is alive anywhere on this backend. */
    default boolean alive(String templateId) {
        return false;
    }
}
