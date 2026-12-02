package de.aetherion.guilds.structure;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Thin bars lying flat on the ground that only one player sees: a frame round a footprint, an arrowhead, a small
 * square on one cell, a line along a run of cells. The Build Tool's suggested spots are drawn with them, and so can
 * anything else that marks a place without particles.
 *
 * <p>Every piece is a non-persistent BlockDisplay hidden from everybody but its viewer, born as a sliver and drawn
 * out over a few ticks (as the island border grows in). Pieces that overlap sit at slightly different heights, so
 * no two faces ever share a plane and flicker.
 */
public final class GroundFrame {

    /** A frame bar: thin enough to read as a line, wide enough to see across the yard. */
    private static final float BAR = 0.07f;
    /** A belt line is a touch wider than a frame bar. */
    private static final float LINE = 0.1f;
    private static final float HEIGHT = 0.02f;
    /** Frame bars lie this far outside the block bounds, so a hologram's own floor plate never covers them. */
    private static final float OUTSET = 0.05f;
    /** Bars and lines float just above the ground's top face; ticks and arrowheads a hair higher. */
    private static final float LIFT = 0.005f;
    private static final float TICK_LIFT = 0.009f;
    private static final float ARROW_LIFT = 0.013f;
    /** How far an arrowhead's arms reach back from its tip (and to each side): 45 degree arms. */
    private static final double ARM = 0.3;
    private static final float TICK = 0.5f;
    private static final float SLIVER = 0.001f;
    private static final int GROW_TICKS = 8;
    /** About 38 blocks: the yard round the Hub, not the whole island. */
    private static final float VIEW_RANGE = 0.6f;

    private GroundFrame() {
    }

    /**
     * The four sides of a footprint (inclusive block bounds) on the ground whose top face is at {@code floor}; they
     * draw themselves round clockwise. {@code glow} null = no glow.
     */
    public static List<BlockDisplay> frame(Plugin plugin, Player viewer, World world, int minX, int minZ, int maxX,
                                           int maxZ, double floor, BlockData look, Color glow) {
        double x0 = minX - OUTSET - BAR;
        double x1 = maxX + 1 + OUTSET + BAR;
        double z0 = minZ - OUTSET;
        double z1 = maxZ + 1 + OUTSET;
        List<BlockDisplay> out = new ArrayList<>(4);
        // north and south run the full width and close the corners; east and west fit in between
        out.add(flat(plugin, viewer, world, x0, z0 - BAR, x1, z0, 1, 0, floor, LIFT, look, glow));
        out.add(flat(plugin, viewer, world, x1 - BAR, z0, x1, z1, 0, 1, floor, LIFT, look, glow));
        out.add(flat(plugin, viewer, world, x0, z1, x1, z1 + BAR, -1, 0, floor, LIFT, look, glow));
        out.add(flat(plugin, viewer, world, x0, z0, x0 + BAR, z1, 0, -1, floor, LIFT, look, glow));
        return out;
    }

    /** An arrowhead of two short bars with its tip at (tipX, tipZ), pointing (dx, dz): the way something faces. */
    public static List<BlockDisplay> arrow(Plugin plugin, Player viewer, World world, double tipX, double tipZ, int dx,
                                           int dz, double floor, BlockData look, Color glow) {
        List<BlockDisplay> out = new ArrayList<>(2);
        for (int side = -1; side <= 1; side += 2) {
            // each arm runs from ARM back and ARM aside up to the tip
            double sx = tipX - ARM * dx - side * ARM * dz;
            double sz = tipZ - ARM * dz + side * ARM * dx;
            double ux = tipX - sx;
            double uz = tipZ - sz;
            float length = (float) Math.hypot(ux, uz);
            // a turn about +y carries +x onto (cos a, 0, -sin a), and the bar's width (local +z) onto (sin a, 0, cos a)
            float angle = (float) Math.atan2(-uz, ux);
            Vector3f shift = new Vector3f((float) (-BAR / 2 * Math.sin(angle)), ARROW_LIFT,
                    (float) (-BAR / 2 * Math.cos(angle)));
            out.add(spawn(plugin, viewer, new Location(world, sx, floor, sz), look, glow,
                    new Transformation(new Vector3f(shift), new Quaternionf().rotateY(angle),
                            new Vector3f(SLIVER, HEIGHT, BAR), new Quaternionf()),
                    new Transformation(new Vector3f(shift), new Quaternionf().rotateY(angle),
                            new Vector3f(length, HEIGHT, BAR), new Quaternionf())));
        }
        return out;
    }

    /** A small square in the middle of one cell (a belt's start, say). */
    public static BlockDisplay tick(Plugin plugin, Player viewer, World world, int x, int z, double floor,
                                    BlockData look, Color glow) {
        return spawn(plugin, viewer, new Location(world, x + 0.5, floor, z + 0.5), look, glow,
                new Transformation(new Vector3f(0f, TICK_LIFT, 0f), new Quaternionf(),
                        new Vector3f(SLIVER, HEIGHT, SLIVER), new Quaternionf()),
                new Transformation(new Vector3f(-TICK / 2, TICK_LIFT, -TICK / 2), new Quaternionf(),
                        new Vector3f(TICK, HEIGHT, TICK), new Quaternionf()));
    }

    /**
     * A thin line through the middle of a run of cells (in the order goods run), one display per straight leg,
     * drawn out the way the goods go. It starts {@code skip} blocks past the first cell's middle and ends on the
     * last cell's far edge, where the run turns into what it feeds.
     */
    public static List<BlockDisplay> line(Plugin plugin, Player viewer, World world, List<Spot.Cell> cells,
                                          double floor, double skip, BlockData look, Color glow) {
        List<BlockDisplay> out = new ArrayList<>();
        int start = 0;
        for (int i = 1; i < cells.size(); i++) {
            Spot.Cell a = cells.get(i - 1);
            Spot.Cell b = cells.get(i);
            int dx = Integer.signum(b.x() - a.x());
            int dz = Integer.signum(b.z() - a.z());
            boolean last = i == cells.size() - 1;
            if (!last && Integer.signum(cells.get(i + 1).x() - b.x()) == dx
                    && Integer.signum(cells.get(i + 1).z() - b.z()) == dz) {
                continue; // the leg goes on straight
            }
            Spot.Cell from = cells.get(start);
            // a leg reaches half a line past a bend, so two legs close the corner
            double back = start == 0 ? -skip : LINE / 2;
            double on = last ? 0.5 : LINE / 2;
            double sx = from.x() + 0.5 - back * dx;
            double sz = from.z() + 0.5 - back * dz;
            double ex = b.x() + 0.5 + on * dx;
            double ez = b.z() + 0.5 + on * dz;
            double x0 = dx != 0 ? Math.min(sx, ex) : sx - LINE / 2;
            double x1 = dx != 0 ? Math.max(sx, ex) : sx + LINE / 2;
            double z0 = dz != 0 ? Math.min(sz, ez) : sz - LINE / 2;
            double z1 = dz != 0 ? Math.max(sz, ez) : sz + LINE / 2;
            out.add(flat(plugin, viewer, world, x0, z0, x1, z1, dx, dz, floor, LIFT, look, glow));
            start = i;
        }
        return out;
    }

    /** New look and glow for pieces that already stand (nothing respawns). {@code glow} null = no glow. */
    public static void tint(List<BlockDisplay> displays, BlockData look, Color glow) {
        for (BlockDisplay display : displays) {
            if (display.isValid()) {
                display.setBlock(look);
                glow(display, glow);
            }
        }
    }

    /** Are all of them still in the world (a chunk unload takes them)? */
    public static boolean standing(List<BlockDisplay> displays) {
        for (BlockDisplay display : displays) {
            if (!display.isValid()) {
                return false;
            }
        }
        return true;
    }

    /** Takes them all down and empties the list. */
    public static void clear(List<BlockDisplay> displays) {
        for (BlockDisplay display : displays) {
            display.remove();
        }
        displays.clear();
    }

    // ------------------------------------------------------------------------------------------------

    /** One flat box over [x0, x1] x [z0, z1], drawn out along (dx, dz) from its trailing edge. */
    private static BlockDisplay flat(Plugin plugin, Player viewer, World world, double x0, double z0, double x1,
                                     double z1, int dx, int dz, double floor, float lift, BlockData look, Color glow) {
        float w = (float) (x1 - x0);
        float d = (float) (z1 - z0);
        // born as a sliver on the edge it grows from (the far edge when it grows toward -x or -z)
        Vector3f born = new Vector3f(dx < 0 ? w - SLIVER : 0f, lift, dz < 0 ? d - SLIVER : 0f);
        Vector3f bornSize = new Vector3f(dx != 0 ? SLIVER : w, HEIGHT, dz != 0 ? SLIVER : d);
        return spawn(plugin, viewer, new Location(world, x0, floor, z0), look, glow,
                new Transformation(born, new Quaternionf(), bornSize, new Quaternionf()),
                new Transformation(new Vector3f(0f, lift, 0f), new Quaternionf(), new Vector3f(w, HEIGHT, d),
                        new Quaternionf()));
    }

    /** One piece for the viewer only: born as {@code born}, drawn out to {@code full} two ticks later. */
    private static BlockDisplay spawn(Plugin plugin, Player viewer, Location at, BlockData look, Color glow,
                                      Transformation born, Transformation full) {
        BlockDisplay display = at.getWorld().spawn(at, BlockDisplay.class, d -> {
            d.setVisibleByDefault(false);
            d.setPersistent(false);
            d.setBlock(look);
            d.setTransformation(born);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setShadowRadius(0f);
            d.setViewRange(VIEW_RANGE);
            glow(d, glow);
            d.addScoreboardTag(GhostView.TAG);
        });
        viewer.showEntity(plugin, display);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (display.isValid()) {
                display.setInterpolationDelay(0);
                display.setInterpolationDuration(GROW_TICKS);
                display.setTransformation(full);
            }
        }, 2L);
        return display;
    }

    /** Glows in that colour, or not at all for null. */
    private static void glow(BlockDisplay display, Color glow) {
        display.setGlowing(glow != null);
        display.setGlowColorOverride(glow);
    }
}
