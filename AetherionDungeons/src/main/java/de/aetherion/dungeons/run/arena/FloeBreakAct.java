package de.aetherion.dungeons.run.arena;

import de.aetherion.dungeons.run.pool.Mark;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.BlockDisplay;

import java.util.ArrayList;
import java.util.List;

/**
 * The frozen lake of the Floor 2 arena breaks along a seam ({@code floe_break}, index: the {@code seam} mark, in the
 * order the director wants): the seam's line of the ice row, widened to {@code arena.floe.width} cells, turns to
 * black water, and whatever ice or snow stood on it goes with it. What is left are floes between channels. A few
 * slabs of the broken ice tip and sink (block displays). Answers with the middle of the seam, feet on the ice.
 */
final class FloeBreakAct implements ArenaAct {

    @Override
    public Location act(Arena arena, int index) {
        List<Mark> seams = arena.marks("seam");
        if (index < 0 || index >= seams.size() || !seams.get(index).box()) {
            return null;
        }
        int[] w = widened(arena, seams.get(index));
        int x1 = w[0], y = w[1], z1 = w[2], x2 = w[3], z2 = w[4];
        boolean alongX = w[5] == 1;
        ConfigurationSection floe = floe(arena);
        int sinking = floe == null ? 6 : floe.getInt("debris", 6);
        int length = Math.max(1, alongX ? x2 - x1 + 1 : z2 - z1 + 1);
        int every = Math.max(1, length / Math.max(1, sinking));
        List<BlockDisplay> slabs = new ArrayList<>();
        int n = 0;
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                Block ice = arena.built.world.getBlockAt(x, y, z);
                if (!TombBreakAct.ICE.contains(ice.getType())) {
                    continue;
                }
                BlockData data = ice.getBlockData();
                ice.setType(Material.WATER, false);
                for (int up = 1; up <= 4; up++) {
                    Block above = arena.built.world.getBlockAt(x, y + up, z);
                    if (TombBreakAct.ICE.contains(above.getType())) {
                        above.setType(Material.AIR, false);
                    }
                }
                boolean middleRow = alongX ? z == (z1 + z2) / 2 : x == (x1 + x2) / 2;
                if (middleRow && slabs.size() < sinking && n++ % every == 0) {
                    slabs.add(ice.getWorld().spawn(ice.getLocation(), BlockDisplay.class, d -> {
                        d.setPersistent(false);
                        d.setBlock(data);
                    }));
                }
            }
        }
        Location middle = new Location(arena.built.world, (x1 + x2 + 1) / 2.0, y + 1, (z1 + z2 + 1) / 2.0);
        arena.sounds.at(middle, "floe-break");
        if (slabs.isEmpty()) {
            return middle;
        }
        Bukkit.getScheduler().runTaskLater(arena.plugin, () -> {
            int i = 0;
            for (BlockDisplay slab : slabs) {
                if (!slab.isValid()) {
                    continue;
                }
                Location to = slab.getLocation().add(0, -1.6, 0);
                to.setPitch((i++ % 2 == 0 ? 1 : -1) * 35f);
                slab.setTeleportDuration(30);
                slab.teleport(to);
            }
        }, 2L);
        Bukkit.getScheduler().runTaskLater(arena.plugin, () -> slabs.forEach(BlockDisplay::remove), 40L);
        return middle;
    }

    static ConfigurationSection floe(Arena arena) {
        return arena.numbers() == null ? null : arena.numbers().getConfigurationSection("floe");
    }

    /**
     * The seam's cells as the break widens them: {x1, y, z1, x2, z2, alongX ? 1 : 0} in the world. The mark is one
     * cell wide; the break takes {@code arena.floe.width} cells across it.
     */
    static int[] widened(Arena arena, Mark seam) {
        int[] b = arena.built.box(arena.room, seam);
        ConfigurationSection floe = floe(arena);
        int width = floe == null ? 3 : Math.max(1, floe.getInt("width", 3));
        int half = (width - 1) / 2;
        boolean alongX = b[3] - b[0] >= b[5] - b[2];
        return new int[] {
                alongX ? b[0] : b[0] - half, b[1], alongX ? b[2] - half : b[2],
                alongX ? b[3] : b[3] + half, alongX ? b[5] + half : b[5], alongX ? 1 : 0};
    }
}
