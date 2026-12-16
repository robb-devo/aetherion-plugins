package de.aetherion.dungeons.run.arena;

import de.aetherion.dungeons.run.pool.Mark;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;

import java.util.List;

/**
 * A row of the arena's lamps goes dark or comes back: the light blocks on the row's line are taken away and put
 * back. The lamp props stay as they are until the pack has an unlit state for them.
 */
final class LampRowAct implements ArenaAct {

    private final boolean on;

    LampRowAct(boolean on) {
        this.on = on;
    }

    @Override
    public Location act(Arena arena, int index) {
        List<Mark> rows = arena.marks("lamp_row");
        if (index < 0 || index >= rows.size() || !rows.get(index).box()) {
            return null;
        }
        Location at = arena.at(rows.get(index));
        if (on) {
            if (arena.darkened.containsKey(index)) {
                arena.restore(index);
                arena.sounds.at(at, "lamps-on");
            }
            return at;
        }
        if (arena.darkened.containsKey(index)) {
            return at;
        }
        int[] b = arena.built.box(arena.room, rows.get(index));
        for (int x = b[0]; x <= b[3]; x++) {
            for (int y = b[1]; y <= b[4]; y++) {
                for (int z = b[2]; z <= b[5]; z++) {
                    Block block = arena.built.world.getBlockAt(x, y, z);
                    if (block.getType() == Material.LIGHT) {
                        arena.darken(index, block);
                    }
                }
            }
        }
        arena.darkened.computeIfAbsent(index, key -> new java.util.ArrayList<>());
        arena.sounds.at(at, "lamps-off");
        return at;
    }
}
