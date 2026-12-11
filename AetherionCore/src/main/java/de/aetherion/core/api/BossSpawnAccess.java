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

    /**
     * Gives a mob that is no boss a modelled body of the boss forge (the shades of the Exile's rifts). The body
     * walks, strikes, flinches and bursts with the mob; the mob itself is not seen from then on. Call it in the
     * tick the mob was spawned, after the spawn call returned.
     *
     * @return false when this backend has no such body: the mob keeps the look it has
     */
    default boolean dress(org.bukkit.entity.LivingEntity mob, String bodyId) {
        return false;
    }

    /** True when this backend has the modelled body {@code bodyId} and bodies are switched on. */
    default boolean hasBody(String bodyId) {
        return false;
    }

    /**
     * The item that shows one part of a body of the boss forge on its own (what a monster throws:
     * {@code mob_shot_stone} / {@code shot}), or null when this backend has none.
     */
    default org.bukkit.inventory.ItemStack bodyPart(String bodyId, String part) {
        return null;
    }

    /**
     * True while this mob is shown as a modelled body (a boss, a minion, a shade, a monster): nothing may make the
     * mob itself visible again, or it shows through its body.
     */
    default boolean wearsBody(org.bukkit.entity.Entity mob) {
        return false;
    }

    /** The body {@link #dress} gave this mob bursts into its parts; the mob stays unseen (it is about to go). */
    default void burst(org.bukkit.entity.LivingEntity mob) {
    }

    /** The body {@link #dress} gave this mob goes, and the mob is seen as itself again. */
    default void undress(org.bukkit.entity.LivingEntity mob) {
    }

    /** One line for the staff about every mob that wears a body (how many, parts, detail, cost a tick). */
    default String wardrobe() {
        return "no wardrobe on this backend";
    }

    /**
     * The item that shows a modelled piece of the boss forge ({@code <set>/<piece>}, BossEngine's
     * {@code boss-blocks.json}): on an item display with the display transform NONE it fills the unit cube a block
     * display fills under the same transformation. For props that stand in the world before their boss does
     * (Caedmon's sword in the crater).
     *
     * @return null when this backend has no such piece: the caller shows what it showed before
     */
    default org.bukkit.inventory.ItemStack piece(String key) {
        return null;
    }

    /** True while a boss of this template is alive anywhere on this backend. */
    default boolean alive(String templateId) {
        return false;
    }
}
