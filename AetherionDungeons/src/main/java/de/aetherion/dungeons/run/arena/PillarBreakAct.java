package de.aetherion.dungeons.run.arena;

import de.aetherion.dungeons.run.pool.Mark;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;

import java.util.ArrayList;
import java.util.List;

/**
 * A pillar breaks: its blocks above the first two go, a number of them fall as debris (block displays, never
 * falling blocks) and a stump stays.
 */
final class PillarBreakAct implements ArenaAct {

    private static final int STUMP = 2;

    @Override
    public Location act(Arena arena, int index) {
        List<Mark> pillars = arena.marks("pillar");
        if (index < 0 || index >= pillars.size()) {
            return null;
        }
        Mark mark = pillars.get(index);
        double[] at = mark.at();
        int tx = (int) Math.floor(at[0]);
        int tz = (int) Math.floor(at.length == 2 ? at[1] : at[2]);
        int[] a = arena.room.cell(tx, tz);
        int[] b = arena.room.cell(tx + 1, tz + 1);
        int minX = Math.min(a[0], b[0]);
        int minZ = Math.min(a[1], b[1]);
        int floorTop = arena.built.floorY + 1;
        int top = arena.built.floorY + arena.room.room.height;
        int debris = arena.numbers() == null ? 0 : arena.numbers().getInt("debris");
        List<BlockDisplay> falling = new ArrayList<>();
        for (int y = floorTop + STUMP; y <= top; y++) {
            for (int x = minX; x <= minX + 1; x++) {
                for (int z = minZ; z <= minZ + 1; z++) {
                    Block block = arena.built.world.getBlockAt(x, y, z);
                    if (block.getType().isAir() || block.getType() == Material.BARRIER) {
                        continue;
                    }
                    BlockData data = block.getBlockData();
                    block.setType(Material.AIR, false);
                    if (falling.size() < debris) {
                        Location from = block.getLocation();
                        BlockDisplay piece = from.getWorld().spawn(from, BlockDisplay.class, d -> {
                            d.setPersistent(false);
                            d.setBlock(data);
                        });
                        falling.add(piece);
                    }
                }
            }
        }
        Location middle = new Location(arena.built.world, minX + 1.0, floorTop, minZ + 1.0);
        if (falling.isEmpty()) {
            return middle;
        }
        arena.sounds.at(middle, "pillar-break");
        Bukkit.getScheduler().runTaskLater(arena.plugin, () -> {
            int n = 0;
            for (BlockDisplay piece : falling) {
                if (!piece.isValid()) {
                    continue;
                }
                double angle = n++ * 2.4;
                double out = 0.8 + (n % 4) * 0.7;
                piece.setTeleportDuration(12 + n % 6);
                piece.teleport(new Location(piece.getWorld(), middle.getX() + Math.cos(angle) * out, floorTop,
                        middle.getZ() + Math.sin(angle) * out));
            }
        }, 2L);
        Bukkit.getScheduler().runTaskLater(arena.plugin, () -> falling.forEach(BlockDisplay::remove), 70L);
        return middle;
    }
}
