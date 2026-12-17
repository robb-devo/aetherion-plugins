package de.aetherion.dungeons.run.mob;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/**
 * What a kind of monster does beside its plain blow (floors.yml {@code move} / {@code moves}). A move starts with
 * a tell the player can read and step out of; its numbers come from {@code moves.<id>}.
 */
public interface Move {

    /** A move that is running: called every tick until it returns false. */
    interface Action {
        boolean tick();

        /** The monster died or the room ended while the move ran. */
        default void end() {
        }
    }

    /** Starts the move at this target, or returns null when it cannot start now. */
    Action start(Monster self, Player target, MoveSpec spec, MoveKit kit);

    /** True for a move that is always on instead of being started (a shield). */
    default boolean passive() {
        return false;
    }

    /** Every tick for a passive move. */
    default void passive(Monster self, MoveSpec spec, MoveKit kit) {
    }

    /** What the monster takes of a hit while it has this move. */
    default double taken(Monster self, MoveSpec spec, MoveKit kit, Entity attacker, double damage) {
        return damage;
    }
}
