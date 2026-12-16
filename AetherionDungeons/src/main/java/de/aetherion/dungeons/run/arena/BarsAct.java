package de.aetherion.dungeons.run.arena;

import de.aetherion.dungeons.run.pool.Mark;
import de.aetherion.dungeons.run.pool.PropRow;
import de.aetherion.dungeons.run.world.Props;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.BoundingBox;

import java.util.ArrayList;
import java.util.List;

/**
 * The Sentinel's Lockdown: a row of bars shoots up out of the floor along one of the hall's lines ({@code lane}
 * marks, two ends per line; the index is the line) and stands as a wall until it is sent down again. The bars are
 * props; what stops a player is barrier blocks in the cells of the line, never set into a cell somebody stands in.
 */
final class BarsAct implements ArenaAct {

    private final boolean up;

    BarsAct(boolean up) {
        this.up = up;
    }

    @Override
    public Location act(Arena arena, int index) {
        List<Mark> ends = arena.marks("lane");
        ConfigurationSection numbers = arena.numbers() == null ? null : arena.numbers().getConfigurationSection("bars");
        if (index < 0 || index * 2 + 1 >= ends.size() || numbers == null) {
            return null;
        }
        Location a = arena.at(ends.get(index * 2));
        Location b = arena.at(ends.get(index * 2 + 1));
        Location middle = a.clone().add(b).multiply(0.5);
        middle.setY(a.getY());
        if (up == arena.bars.containsKey(index)) {
            return middle;
        }
        float scale = (float) numbers.getDouble("scale", 1.0);
        float lift = (float) numbers.getDouble("lift", 1.5);
        int height = Math.max(1, numbers.getInt("height", 3));
        if (!up) {
            List<ItemDisplay> row = arena.bars.remove(index);
            int ticks = Math.max(2, numbers.getInt("fall-ticks", 10));
            for (ItemDisplay piece : row) {
                Props.glide(piece, Props.pose(arena.barYaw.getOrDefault(index, 0f), scale, lift, -height - 0.2f), ticks);
            }
            List<Block> blocks = arena.barBlocks.remove(index);
            if (blocks != null) {
                for (Block block : blocks) {
                    if (block.getType() == Material.BARRIER) {
                        block.setType(Material.AIR, false);
                    }
                }
            }
            arena.sounds.at(middle, "arena-bars-down");
            Bukkit.getScheduler().runTaskLater(arena.plugin, () -> row.forEach(ItemDisplay::remove), ticks + 2L);
            return middle;
        }
        double dx = b.getX() - a.getX();
        double dz = b.getZ() - a.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0) {
            return null;
        }
        double ux = dx / length;
        double uz = dz / length;
        // the model is three blocks long along its x: a line along z turns it a quarter
        float yaw = Math.abs(ux) >= Math.abs(uz) ? 0f : 90f;
        double span = 3.0 * scale;
        int cells = (int) Math.round(length) + 1;
        int count = Math.max(1, (int) Math.ceil(cells / span));
        List<ItemDisplay> row = new ArrayList<>();
        int rise = Math.max(1, numbers.getInt("rise-ticks", 4));
        for (int i = 0; i < count; i++) {
            double along = (i + 0.5) * cells / count - 0.5;
            Location at = new Location(a.getWorld(), a.getX() + ux * along, a.getY(), a.getZ() + uz * along);
            ItemDisplay piece = Props.spawn(at, Props.item(numbers.getInt("cmd")), yaw, scale, lift, PropRow.DEFAULT_VIEW);
            piece.setTransformation(Props.pose(yaw, scale, lift, -height - 0.2f));
            row.add(piece);
        }
        // a tick later, so the client has the bars under the floor before they glide up
        Bukkit.getScheduler().runTaskLater(arena.plugin, () -> {
            for (ItemDisplay piece : row) {
                Props.glide(piece, Props.pose(yaw, scale, lift, 0f), rise);
            }
        }, 1L);
        List<Block> blocks = new ArrayList<>();
        int floorTop = a.getBlockY();
        for (int k = 0; k < cells; k++) {
            int x = (int) Math.floor(a.getX() + ux * k);
            int z = (int) Math.floor(a.getZ() + uz * k);
            for (int y = floorTop; y < floorTop + height; y++) {
                Block block = a.getWorld().getBlockAt(x, y, z);
                if (!block.getType().isAir() || !a.getWorld()
                        .getNearbyEntities(BoundingBox.of(block), entity -> entity instanceof LivingEntity).isEmpty()) {
                    continue;
                }
                block.setType(Material.BARRIER, false);
                blocks.add(block);
            }
        }
        arena.bars.put(index, row);
        arena.barYaw.put(index, yaw);
        arena.barBlocks.put(index, blocks);
        arena.sounds.at(middle, "arena-bars");
        return middle;
    }
}
