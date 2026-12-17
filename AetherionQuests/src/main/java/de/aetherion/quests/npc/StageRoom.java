package de.aetherion.quests.npc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * The talk field's room on blocks: a Java port of {@code AetherionHub/tools/mainisle/check.py} {@code stage_room}
 * (2026-12-17, round islelife, Robb: no NPC walks back to its post before it talks). A stage is the NPC's feet cell and
 * the way it faces; it has its room when there is a floor under it, {@link #SIDE} clear cells to each side of it at
 * {@link #HIGH} cells of height (the reply column and the quest card), and {@link #FRONT} cells of air before it,
 * three wide and three high, with a floor under them (where the listener stands).
 * <p>
 * Pure: the blocks come through {@link Cells}, so the rule is tested without a server. check.py's lamp and furniture
 * test is left out here: at run time furniture and lamps are display props, not blocks.
 */
public final class StageRoom {

    /** check.py {@code SIDE, HIGH, FRONT}. */
    public static final int SIDE = 3;
    public static final int HIGH = 4;
    public static final int FRONT = 3;

    /** check.py {@code PLANTS}: nothing to bump into. */
    static final Set<String> PLANTS = Set.of("short_grass", "tall_grass", "fern", "large_fern", "dead_bush",
            "pink_petals", "dandelion", "poppy", "blue_orchid", "allium", "azure_bluet", "red_tulip", "orange_tulip",
            "white_tulip", "pink_tulip", "oxeye_daisy", "cornflower", "lily_of_the_valley", "sunflower", "lilac",
            "rose_bush", "peony", "brown_mushroom", "red_mushroom", "wheat", "carrots", "potatoes", "beetroots",
            "small_dripleaf", "big_dripleaf", "big_dripleaf_stem", "bamboo", "cave_vines", "cave_vines_plant",
            "torchflower");

    /** The blocks around a stage: whether a body passes through the cell (check.py {@code Data.free}). */
    public interface Cells {
        boolean free(int x, int y, int z);
    }

    /** Whether a walk to a cell works out (and how): null where it does not. */
    public interface Reach<T> {
        T to(int x, int y, int z);
    }

    /** A spot that has the talk field's room, facing (fx, fz), and how to get there. */
    public record Found<T>(int x, int y, int z, int fx, int fz, T way) {
    }

    private StageRoom() {
    }

    /** check.py's {@code open} table: a block named {@code name} (no namespace) lets a body through. */
    public static boolean open(String name) {
        if (name == null) {
            return false;
        }
        return "air".equals(name) || "light".equals(name) || "cave_air".equals(name) || PLANTS.contains(name)
                || name.endsWith("_carpet") || "snow".equals(name) || "rail".equals(name) || "torch".equals(name);
    }

    /**
     * What a stage at (x, y, z: the NPC's feet cell) facing (fx, fz) lacks, as reasons in check.py's words; empty when
     * it has its room.
     */
    public static List<String> why(Cells d, int x, int y, int z, int fx, int fz) {
        List<String> why = new ArrayList<>();
        int sx = -fz;
        int sz = fx;
        if (d.free(x, y - 1, z)) {
            why.add("no floor");
        }
        plane:
        for (int k = -SIDE; k <= SIDE; k++) {
            for (int h = 0; h < HIGH; h++) {
                if (!d.free(x + sx * k, y + h, z + sz * k)) {
                    why.add("talk plane blocked at side/height " + k + "/" + h);
                    break plane;
                }
            }
        }
        front:
        for (int j = 1; j <= FRONT; j++) {
            for (int k = -1; k <= 1; k++) {
                for (int h = 0; h < 3; h++) {
                    if (!d.free(x + fx * j + sx * k, y + h, z + fz * j + sz * k)) {
                        why.add("no room before it at " + j + "/" + k + "/" + h);
                        break front;
                    }
                }
            }
        }
        for (int j = 1; j <= FRONT; j++) {
            if (d.free(x + fx * j, y - 1, z + fz * j) && d.free(x + fx * j, y - 2, z + fz * j)) {
                why.add("no floor before it at " + j);
                break;
            }
        }
        return why;
    }

    /** {@link #why} is empty, with no reasons built: the fast check for run time. */
    public static boolean fits(Cells d, int x, int y, int z, int fx, int fz) {
        int sx = -fz;
        int sz = fx;
        if (d.free(x, y - 1, z)) {
            return false;
        }
        for (int k = -SIDE; k <= SIDE; k++) {
            for (int h = 0; h < HIGH; h++) {
                if (!d.free(x + sx * k, y + h, z + sz * k)) {
                    return false;
                }
            }
        }
        for (int j = 1; j <= FRONT; j++) {
            for (int k = -1; k <= 1; k++) {
                for (int h = 0; h < 3; h++) {
                    if (!d.free(x + fx * j + sx * k, y + h, z + fz * j + sz * k)) {
                        return false;
                    }
                }
            }
            if (d.free(x + fx * j, y - 1, z + fz * j) && d.free(x + fx * j, y - 2, z + fz * j)) {
                return false;
            }
        }
        return true;
    }

    /** The one of the four ways (north, south, west, east as {fx, fz}) nearest to the direction (dx, dz). */
    public static int[] facing(double dx, double dz) {
        if (Math.abs(dx) > Math.abs(dz)) {
            return new int[] {dx > 0 ? 1 : -1, 0};
        }
        return new int[] {0, dz >= 0 ? 1 : -1};
    }

    /** A body stands in the cell: a floor under it and two cells of air. */
    public static boolean standable(Cells d, int x, int y, int z) {
        return !d.free(x, y - 1, z) && d.free(x, y, z) && d.free(x, y + 1, z);
    }

    /**
     * The nearest spot within {@code radius} blocks of (x, y, z) (feet heights one up or down count too) where a stage
     * facing the listener at (px, pz) has its room and {@code reach} finds a way to; null when there is none. The
     * NPC's own cell is tried first.
     */
    public static <T> Found<T> nearest(Cells d, int x, int y, int z, double px, double pz, int radius, Reach<T> reach) {
        List<int[]> cells = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) {
                    continue;
                }
                for (int dy = -1; dy <= 1; dy++) {
                    cells.add(new int[] {x + dx, y + dy, z + dz, dx * dx + dz * dz, Math.abs(dy)});
                }
            }
        }
        cells.sort(Comparator.<int[]>comparingInt(c -> c[3]).thenComparingInt(c -> c[4])
                .thenComparingInt(c -> c[0]).thenComparingInt(c -> c[2]));
        for (int[] c : cells) {
            if (!standable(d, c[0], c[1], c[2])) {
                continue;
            }
            int[] f = facing(px - (c[0] + 0.5), pz - (c[2] + 0.5));
            if (!fits(d, c[0], c[1], c[2], f[0], f[1])) {
                continue;
            }
            T way = reach.to(c[0], c[1], c[2]);
            if (way != null) {
                return new Found<>(c[0], c[1], c[2], f[0], f[1], way);
            }
        }
        return null;
    }
}
