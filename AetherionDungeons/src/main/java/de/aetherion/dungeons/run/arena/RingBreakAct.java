package de.aetherion.dungeons.run.arena;

import de.aetherion.dungeons.run.pool.Mark;
import de.aetherion.dungeons.run.world.BuiltRun;
import de.aetherion.dungeons.run.world.Props;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A ring of the Floor 3 arena's floor breaks away into the void ({@code ring}, index 1: the outer ring, the boxes
 * {@code ring1}; index 2: the inner, {@code ring2}): every block of its boxes goes, from the template's lowest layer
 * to y 5, in waves from the hall's walls in towards the throne's platform, a cell's width every
 * {@code arena.ring.wave-ticks}. What stood on it with the role {@code ring<index>} (the court kneeling in ash, its
 * vigil fires, the seams) tips and falls with the wave under it; some of the floor falls as block displays, never
 * falling blocks. The causeways and the platform are no part of a ring and stand. Answers with the platform's middle
 * on its floor.
 */
final class RingBreakAct implements ArenaAct {

    @Override
    public Location act(Arena arena, int index) {
        List<Mark> boxes = arena.marks("ring" + index);
        Mark platform = arena.room.room.mark("platform");
        if (boxes.isEmpty() || platform == null || !platform.box()) {
            return null;
        }
        Location middle = arena.at(platform);
        middle.setY(arena.built.floorY + 1);
        double mx = middle.getX();
        double mz = middle.getZ();
        // the ring's columns by how far out they lie (the squares about the platform's middle)
        TreeMap<Integer, List<int[]>> waves = new TreeMap<>();
        for (Mark mark : boxes) {
            if (!mark.box()) {
                continue;
            }
            int[] b = arena.built.box(arena.room, mark);
            for (int x = b[0]; x <= b[3]; x++) {
                for (int z = b[2]; z <= b[5]; z++) {
                    int d = (int) Math.floor(Math.max(Math.abs(x + 0.5 - mx), Math.abs(z + 0.5 - mz)));
                    waves.computeIfAbsent(d, key -> new ArrayList<>()).add(new int[] {x, z, b[1], b[4]});
                }
            }
        }
        if (waves.isEmpty()) {
            return null;
        }
        ConfigurationSection ring = arena.numbers() == null ? null : arena.numbers().getConfigurationSection("ring");
        int waveTicks = ring == null ? 3 : Math.max(1, ring.getInt("wave-ticks", 3));
        int debris = ring == null ? 24 : Math.max(0, ring.getInt("debris", 24));
        int sink = ring == null ? 40 : Math.max(8, ring.getInt("sink-ticks", 40));
        double drop = ring == null ? 30.0 : ring.getDouble("drop", 30.0);
        int perWave = Math.max(1, Math.round(debris / (float) waves.size()));
        // what stands on the ring goes with the wave under it
        Map<Integer, List<BuiltRun.RoleProp>> standing = new TreeMap<>();
        for (BuiltRun.RoleProp prop : arena.built.roleProps(arena.room.index, "ring" + index)) {
            Location at = prop.display() != null && prop.display().isValid() ? prop.display().getLocation() : prop.at();
            int d = (int) Math.floor(Math.max(Math.abs(at.getX() - mx), Math.abs(at.getZ() - mz)));
            Integer wave = waves.floorKey(d) != null ? waves.floorKey(d) : waves.ceilingKey(d);
            standing.computeIfAbsent(wave, key -> new ArrayList<>()).add(prop);
        }
        int step = 0;
        for (Map.Entry<Integer, List<int[]>> wave : waves.descendingMap().entrySet()) {
            List<int[]> cells = wave.getValue();
            List<BuiltRun.RoleProp> props = standing.getOrDefault(wave.getKey(), List.of());
            Bukkit.getScheduler().runTaskLater(arena.plugin,
                    () -> breakWave(arena, cells, props, perWave, sink, drop), 1L + (long) step * waveTicks);
            step++;
        }
        arena.sounds.at(middle, "ring-break");
        return middle;
    }

    private static void breakWave(Arena arena, List<int[]> cells, List<BuiltRun.RoleProp> props, int debris, int sink,
                                  double drop) {
        World world = arena.built.world;
        List<BlockDisplay> falling = new ArrayList<>();
        int every = Math.max(1, cells.size() / Math.max(1, debris));
        int n = 0;
        for (int[] cell : cells) {
            boolean shown = false;
            for (int y = cell[3]; y >= cell[2]; y--) {
                Block block = world.getBlockAt(cell[0], y, cell[1]);
                Material type = block.getType();
                if (type.isAir()) {
                    continue;
                }
                BlockData data = block.getBlockData();
                block.setType(Material.AIR, false);
                if (!shown && type.isSolid() && type != Material.BARRIER) {
                    shown = true;
                    if (falling.size() < debris && n++ % every == 0) {
                        falling.add(world.spawn(block.getLocation(), BlockDisplay.class, d -> {
                            d.setPersistent(false);
                            d.setBlock(data);
                        }));
                    }
                }
            }
        }
        for (BuiltRun.RoleProp prop : props) {
            fall(arena, prop.display(), sink, drop);
        }
        if (falling.isEmpty()) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(arena.plugin, () -> {
            int i = 0;
            for (BlockDisplay piece : falling) {
                if (!piece.isValid()) {
                    continue;
                }
                Location to = piece.getLocation().add(0, -drop, 0);
                to.setPitch((i % 2 == 0 ? 1 : -1) * (20f + 9f * (i % 3)));
                to.setYaw(i * 47f);
                i++;
                piece.setTeleportDuration(Math.min(59, sink));
                piece.teleport(to);
            }
        }, 2L);
        Bukkit.getScheduler().runTaskLater(arena.plugin, () -> falling.forEach(BlockDisplay::remove), sink + 6L);
    }

    /** A prop on the breaking floor: it tips, slowly at first, then drops into the dark and is gone. */
    private static void fall(Arena arena, ItemDisplay display, int sink, double drop) {
        if (display == null || !display.isValid()) {
            return;
        }
        Transformation now = display.getTransformation();
        float tilt = (float) Math.toRadians((display.getEntityId() % 2 == 0 ? 1 : -1) * 14.0);
        Quaternionf tipped = new Quaternionf().rotateX(tilt).mul(now.getLeftRotation());
        Vector3f first = new Vector3f(now.getTranslation()).add(0f, -0.8f, 0f);
        Props.glide(display, new Transformation(first, tipped, now.getScale(), now.getRightRotation()), 6);
        Bukkit.getScheduler().runTaskLater(arena.plugin, () -> {
            if (!display.isValid()) {
                return;
            }
            Quaternionf over = new Quaternionf().rotateX(tilt * 3f).mul(now.getLeftRotation());
            Vector3f down = new Vector3f(now.getTranslation()).add(0f, (float) -drop, 0f);
            Props.glide(display, new Transformation(down, over, now.getScale(), now.getRightRotation()), sink - 6);
        }, 7L);
        Bukkit.getScheduler().runTaskLater(arena.plugin, display::remove, sink + 4L);
    }
}
