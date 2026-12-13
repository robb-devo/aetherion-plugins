package de.aetherion.foraging;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.Vector;

import java.util.Set;

/**
 * Where a tree can fall (A-51, Foraging's own mechanic). A trunk tips over its base towards a
 * direction; the lane is the quarter circle it sweeps on the way down. Another tree's trunk, a wall or
 * a hill in that sweep stops it early: a hang-up, which is a rough fell. Leaves of other trees, grass
 * and flowers don't count: the trunk crashes through them.
 */
final class FellLane {

    /** A hit at or past this angle counts as "resting on the slope", not a hang-up. */
    static final double REST_ANGLE = 75.0d;
    private static final int[] SWEEP_DEGREES = {10, 20, 30, 40, 50, 60, 70, 80, 90};

    /** How a fall in one direction ends. {@code hitAngle} 90 = lies flat, clear. */
    record Result(double hitAngle, Location hitAt) {
        boolean clear() {
            return hitAngle >= REST_ANGLE;
        }
    }

    private FellLane() {
    }

    /**
     * @param base  stump centre at the stump block's bottom (x+.5, y, z+.5)
     * @param dir   horizontal unit direction
     * @param reach trunk + crown height in blocks
     * @param own   block keys of this tree ({@link #key}) — never in its own way
     */
    static Result sweep(Location base, Vector dir, int reach, Set<Long> own) {
        World world = base.getWorld();
        if (world == null) {
            return new Result(90.0d, null);
        }
        for (int degrees : SWEEP_DEGREES) {
            double a = Math.toRadians(degrees);
            double sin = Math.sin(a);
            double cos = Math.cos(a);
            for (int h = 2; h <= reach; h++) {
                double x = base.getX() + dir.getX() * h * sin;
                double y = base.getY() + 0.5d + h * cos;
                double z = base.getZ() + dir.getZ() * h * sin;
                Block block = world.getBlockAt((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
                if (blocks(block, own)) {
                    return new Result(Math.max(5.0d, degrees - 5.0d), block.getLocation().add(0.5d, 0.5d, 0.5d));
                }
            }
        }
        return new Result(90.0d, null);
    }

    static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFFL);
    }

    private static boolean blocks(Block block, Set<Long> own) {
        if (own.contains(key(block.getX(), block.getY(), block.getZ()))) {
            return false;
        }
        Material type = block.getType();
        if (type.isAir() || block.isPassable()) {
            return false;
        }
        String name = type.name();
        if (name.endsWith("_LEAVES") || name.equals("VINE") || name.endsWith("_WART_BLOCK")
                || name.equals("SHROOMLIGHT") || name.endsWith("AZALEA") || name.equals("MOSS_CARPET")
                || name.endsWith("_CARPET") || name.equals("SNOW") || name.equals("COBWEB")) {
            return false;
        }
        return type.isSolid();
    }
}
