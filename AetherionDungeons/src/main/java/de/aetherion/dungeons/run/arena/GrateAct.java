package de.aetherion.dungeons.run.arena;

import de.aetherion.dungeons.run.pool.Mark;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.TrapDoor;

import java.util.List;

/** A floor grate (3 x 3 iron trapdoors in the floor row over a shallow pit) swings open or shut. */
final class GrateAct implements ArenaAct {

    private final boolean open;

    GrateAct(boolean open) {
        this.open = open;
    }

    @Override
    public Location act(Arena arena, int index) {
        List<Mark> grates = arena.marks("grate");
        if (index < 0 || index >= grates.size()) {
            return null;
        }
        Location at = arena.at(grates.get(index));
        int y = at.getBlockY() - 1;
        boolean moved = false;
        for (int x = at.getBlockX() - 1; x <= at.getBlockX() + 1; x++) {
            for (int z = at.getBlockZ() - 1; z <= at.getBlockZ() + 1; z++) {
                Block block = at.getWorld().getBlockAt(x, y, z);
                if (block.getBlockData() instanceof TrapDoor door && door.isOpen() != open) {
                    door.setOpen(open);
                    block.setBlockData(door, false);
                    moved = true;
                }
            }
        }
        if (moved) {
            arena.sounds.at(at, "grate");
        }
        return at;
    }
}
