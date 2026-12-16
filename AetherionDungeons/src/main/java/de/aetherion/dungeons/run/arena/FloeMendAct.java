package de.aetherion.dungeons.run.arena;

import de.aetherion.dungeons.run.pool.Mark;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;

import java.util.List;

/**
 * Once the Frostbound is down the lake freezes over again ({@code floe_mend}, index: the {@code seam} mark): the
 * water of the broken seam turns to packed ice, a shade off the lake around it, so the scar of the fight stays to be
 * seen until the arena is pasted fresh for the next run. Answers with the middle of the seam, feet on the ice.
 */
final class FloeMendAct implements ArenaAct {

    @Override
    public Location act(Arena arena, int index) {
        List<Mark> seams = arena.marks("seam");
        if (index < 0 || index >= seams.size() || !seams.get(index).box()) {
            return null;
        }
        int[] w = FloeBreakAct.widened(arena, seams.get(index));
        int x1 = w[0], y = w[1], z1 = w[2], x2 = w[3], z2 = w[4];
        int healed = 0;
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                Block cell = arena.built.world.getBlockAt(x, y, z);
                if (cell.getType() == Material.WATER) {
                    cell.setType(Material.PACKED_ICE, false);
                    healed++;
                }
            }
        }
        Location middle = new Location(arena.built.world, (x1 + x2 + 1) / 2.0, y + 1, (z1 + z2 + 1) / 2.0);
        if (healed > 0) {
            arena.sounds.at(middle, "floe-mend");
        }
        return middle;
    }
}
