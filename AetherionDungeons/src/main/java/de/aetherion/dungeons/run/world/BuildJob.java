package de.aetherion.dungeons.run.world;

import de.aetherion.dungeons.run.pool.RoomDef;
import de.aetherion.dungeons.run.pool.Template;
import de.aetherion.dungeons.run.pool.Turn;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.plugin.Plugin;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * Work on a world cut into slices: each tick the job works until its time is used up and goes on in the next.
 * Steps run in the order they were added.
 */
public final class BuildJob {

    /** One piece of work; returns true when it is finished, false to be called again in the next tick. */
    public interface Step {
        boolean work(long deadlineNanos);
    }

    private static final Map<String, BlockData[]> PALETTES = new HashMap<>();

    private final Deque<Step> steps = new ArrayDeque<>();
    private long workedNanos;

    public BuildJob then(Step step) {
        steps.add(step);
        return this;
    }

    /** Something small that is done in one go. */
    public BuildJob then(Runnable work) {
        steps.add(deadline -> {
            work.run();
            return true;
        });
        return this;
    }

    public boolean done() {
        return steps.isEmpty();
    }

    public double workedMillis() {
        return workedNanos / 1_000_000.0;
    }

    /** Works for {@code budgetNanos}; true when nothing is left. */
    public boolean tick(long budgetNanos) {
        long started = System.nanoTime();
        long deadline = started + budgetNanos;
        while (!steps.isEmpty()) {
            if (!steps.peek().work(deadline)) {
                break;
            }
            steps.poll();
            if (System.nanoTime() >= deadline) {
                break;
            }
        }
        workedNanos += System.nanoTime() - started;
        return steps.isEmpty();
    }

    public static void forgetPalettes() {
        PALETTES.clear();
    }

    private static BlockData[] palette(RoomDef room, int rot) {
        return PALETTES.computeIfAbsent(room.id + "#" + room.file + "#" + Turn.norm(rot), key -> {
            String[] states = room.template().turnedPalette(rot);
            BlockData[] out = new BlockData[states.length];
            for (int i = 0; i < states.length; i++) {
                String state = states[i];
                if (state.startsWith("minecraft:structure_void")) {
                    continue;
                }
                try {
                    out[i] = Bukkit.createBlockData(state);
                } catch (IllegalArgumentException e) {
                    Bukkit.getLogger().warning("[AetherionDungeons] " + room.id + ": unknown block state " + state);
                }
            }
            return out;
        });
    }

    /** Pins the chunks of a rectangle of blocks, a few per slice (a ticket loads its chunk). */
    public static Step pin(Plugin plugin, World world, int minX, int minZ, int maxX, int maxZ) {
        int fromX = minX >> 4;
        int toX = maxX >> 4;
        int fromZ = minZ >> 4;
        int toZ = maxZ >> 4;
        int[] at = {fromX, fromZ};
        return deadline -> {
            while (at[1] <= toZ) {
                world.addPluginChunkTicket(at[0], at[1], plugin);
                if (++at[0] > toX) {
                    at[0] = fromX;
                    at[1]++;
                }
                if (System.nanoTime() >= deadline) {
                    return at[1] > toZ;
                }
            }
            return true;
        };
    }

    /**
     * Pastes a room's template turned by {@code rot} with its corner at (minX, minZ) and its floor block row at
     * {@code floorY}. Air is left out in a fresh void world ({@code withAir} false).
     */
    public static Step paste(World world, RoomDef room, int rot, int minX, int floorY, int minZ, boolean withAir) {
        int[] index = {0};
        return deadline -> {
            Template template = room.template();
            if (template == null) {
                return true;
            }
            BlockData[] palette = palette(room, rot);
            int baseY = floorY - room.base;
            int size = room.size;
            int total = template.blocks();
            int i = index[0];
            while (i < total) {
                BlockData data = palette[template.state(i)];
                if (data != null && (withAir || !data.getMaterial().isAir())) {
                    int[] cell = Turn.cell(size, rot, template.x(i), template.z(i));
                    world.getBlockAt(minX + cell[0], baseY + template.y(i), minZ + cell[1]).setBlockData(data, false);
                }
                i++;
                if ((i & 127) == 0 && System.nanoTime() >= deadline) {
                    index[0] = i;
                    return false;
                }
            }
            index[0] = i;
            return true;
        };
    }
}
