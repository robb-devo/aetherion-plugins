package de.aetherion.core.api;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Dungeon DEV start / keeper NPC. Implemented by AetherionDungeons.
 */
public interface DungeonAccess {

    ItemStack dungeonKeeperAnchor();

    boolean startTest(Player player, boolean bossOnly, int floor);

    boolean despawnKeeper(Entity entity);

    /**
     * Leave a live dungeon instance before a cross-server handoff.
     * Default no-op when Dungeons is not the transfer owner on this backend.
     */
    default void leaveInstance(Player player) {
    }

    // ---- the Deep (2026-12 rebuild): what the gear side and the bosses ask the run. docs/dungeons/CONTRACTS.md

    /** The player is inside a run (alive or as a shade). */
    default boolean inRun(Player player) {
        return false;
    }

    /** The floor of the player's run (1..3), 0 outside. */
    default int floor(Player player) {
        return 0;
    }

    /** The player has fallen in this run and waits to be raised. */
    default boolean shade(Player player) {
        return false;
    }

    /** Everyone in the player's run, shades too; empty outside a run. */
    default java.util.List<Player> runParty(Player player) {
        return java.util.List.of();
    }

    /** The player has beaten this floor's boss at least once (the gate of the next floor). */
    default boolean cleared(java.util.UUID player, int floor) {
        return false;
    }

    /**
     * The named spots of the boss arena that stands in this world (template marks turned and moved to the world):
     * what a boss's director breaks, drops and climbs. Empty when the world is no run.
     */
    default java.util.Map<String, java.util.List<org.bukkit.Location>> arenaMarks(org.bukkit.World world) {
        return java.util.Map.of();
    }

    /**
     * A boss's director asks the run to change the arena it stands in: the run owns the arena's props, light
     * blocks and barriers, the director owns the timing. Acts of Floor 1's Counting Hall: {@code gate_open},
     * {@code gate_shut} (the inner portcullis), {@code lamp_row_off} / {@code lamp_row_on} (index = row),
     * {@code cage_drop} (index = cage; it falls and stays as cover), {@code pillar_break} (index = pillar),
     * {@code grate_open} / {@code grate_shut} (index = grate). Other floors add their own (CONTRACTS.md section 5).
     * Returns where it happened (the mark's place in the world), or null when the act or the index is unknown.
     */
    default org.bukkit.Location arenaAct(org.bukkit.World world, String act, int index) {
        return null;
    }

    /** A run's boss asks the run to put a fallen player back on whole floor (returns where). */
    default org.bukkit.Location safeFloor(Player player) {
        return null;
    }
}
