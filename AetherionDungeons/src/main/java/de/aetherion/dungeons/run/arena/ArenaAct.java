package de.aetherion.dungeons.run.arena;

import org.bukkit.Location;

/**
 * One thing a boss's director can ask of the arena it stands in ({@code DungeonAccess.arenaAct}, CONTRACTS.md
 * section 5). Returns where it happened, or null when the index names nothing.
 */
public interface ArenaAct {

    Location act(Arena arena, int index);
}
