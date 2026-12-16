package de.aetherion.dungeons.run.arena;

import de.aetherion.dungeons.run.pool.Mark;
import de.aetherion.dungeons.run.world.BuiltRun;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.BlockDisplay;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The tomb of ice on the Floor 2 arena's quay breaks from inside ({@code tomb_break}, index: the {@code tomb_box}
 * mark): every block of ice in the box goes, pieces of it fly out over the quay (block displays, never falling
 * blocks) and the figure that stood in it (the prop row with the role {@code tomb_figure}) is gone, because the
 * boss stands where it stood. Answers with the middle of the box on its floor.
 */
final class TombBreakAct implements ArenaAct {

    static final Set<Material> ICE = EnumSet.of(Material.ICE, Material.PACKED_ICE, Material.BLUE_ICE,
            Material.SNOW, Material.SNOW_BLOCK, Material.POWDER_SNOW);

    @Override
    public Location act(Arena arena, int index) {
        List<Mark> tombs = arena.marks("tomb_box");
        if (index < 0 || index >= tombs.size() || !tombs.get(index).box()) {
            return null;
        }
        int[] b = arena.built.box(arena.room, tombs.get(index));
        Location middle = new Location(arena.built.world, (b[0] + b[3] + 1) / 2.0, b[1], (b[2] + b[5] + 1) / 2.0);
        ConfigurationSection numbers = arena.numbers();
        int debris = numbers == null ? 0 : numbers.getInt("tomb-debris", numbers.getInt("debris"));
        int cells = (b[3] - b[0] + 1) * (b[4] - b[1] + 1) * (b[5] - b[2] + 1);
        int every = Math.max(1, cells / Math.max(1, debris * 3));
        List<BlockDisplay> flying = new ArrayList<>();
        int n = 0;
        for (int y = b[1]; y <= b[4]; y++) {
            for (int x = b[0]; x <= b[3]; x++) {
                for (int z = b[2]; z <= b[5]; z++) {
                    Block block = arena.built.world.getBlockAt(x, y, z);
                    if (!ICE.contains(block.getType())) {
                        continue;
                    }
                    BlockData data = block.getBlockData();
                    block.setType(Material.AIR, false);
                    if (flying.size() < debris && n++ % every == 0) {
                        flying.add(block.getWorld().spawn(block.getLocation(), BlockDisplay.class, d -> {
                            d.setPersistent(false);
                            d.setBlock(data);
                        }));
                    }
                }
            }
        }
        for (BuiltRun.RoleProp figure : arena.built.roleProps(arena.room.index, "tomb_figure")) {
            if (figure.display() != null && figure.display().isValid()) {
                figure.display().remove();
            }
        }
        arena.sounds.at(middle, "tomb-break");
        if (flying.isEmpty()) {
            return middle;
        }
        Bukkit.getScheduler().runTaskLater(arena.plugin, () -> {
            int i = 0;
            for (BlockDisplay piece : flying) {
                if (!piece.isValid()) {
                    continue;
                }
                Location from = piece.getLocation();
                double dx = from.getX() + 0.5 - middle.getX();
                double dz = from.getZ() + 0.5 - middle.getZ();
                double len = Math.max(0.3, Math.sqrt(dx * dx + dz * dz));
                double out = 2.0 + (i++ % 5) * 1.1;
                piece.setTeleportDuration(10 + i % 8);
                piece.teleport(new Location(piece.getWorld(), from.getX() + dx / len * out, middle.getY(),
                        from.getZ() + dz / len * out));
            }
        }, 2L);
        Bukkit.getScheduler().runTaskLater(arena.plugin, () -> flying.forEach(BlockDisplay::remove), 80L);
        return middle;
    }
}
