package de.aetherion.core.api;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The way-finder's arrows: a few painted chevrons on the ground just ahead of a player, pointing along a route, with
 * a slow pulse rolling forward through them. Only that player sees them.
 *
 * <p>One look for the whole network: the harbour's first trail drew these (AetherionQuests {@code TutorialQuestTrail});
 * the tutorial isle and anything else that leads a player somewhere draws the same arrows through this class.
 *
 * <p>The arrows sit on a fixed grid along the route (every {@link #GAP} blocks of its length), so they stay put while
 * the player walks and only the window of {@link #COUNT} arrows moves on. Call {@link #lead} every few ticks while
 * the route is shown and {@link #clear} when it is not.
 */
public final class GroundArrows {

    public static final String TAG = "ae_trail_chevron";
    /**
     * The network's one colour for "this way / this thing" (2026-12-03, Robb: "gelbe markierungen sind doch so absolut
     * übersehbar ... gelb auf hellbraunem hintergrund (werkbank textur) is halt einfach kacke"): a strong magenta. It
     * stands out on grass, wood, sand, stone and against the sky alike; yellow vanished on planks, paths and sand.
     * The ground arrows, the tutorial's arrow in the air, its rings and its outlines all use it.
     */
    public static final Material MARK_BLOCK = Material.MAGENTA_CONCRETE;
    /** {@link #MARK_BLOCK} as a colour: glow outlines and drawn rings. */
    public static final Color MARK_COLOR = Color.fromRGB(0xFF3DDC);
    private static final int COUNT = 8;
    private static final double GAP = 1.8;
    /**
     * How far past an arrow's middle the player is when it goes. 2026-12-03 (Robb: "die sollen erst weggehen, wenn man
     * quasi auf denen steht. aktuell verschwinden die so 3 blöcke vor einem"): it was 1.4 blocks AHEAD of the player;
     * now an arrow stays until the player stands on it.
     */
    private static final double LEAD = -0.25;
    private static final double END_MARGIN = 1.6;
    private static final float ARM_W = 0.09f;
    private static final float ARM_H = 0.02f;
    private static final float ARM_L = 0.42f;
    private static final float ARM_SPREAD = (float) Math.toRadians(40.0);
    private static final float TIP_Z = (float) (ARM_L * Math.cos(Math.toRadians(40.0)) * 0.5);
    private static final float PULSE_SCALE = 1.3f;
    private static final int PULSE_TICKS = 6;
    private static final BlockData PAINT = MARK_BLOCK.createBlockData();
    /** over the ground under the arrow's outline (a little more than its thickness, so no face meets the ground) */
    private static final double LIFT = 0.035;
    /** the most an arrow bridges: half a block (a slab, a path's edge); more and it would hang in the air */
    private static final double STEP_MAX = 0.55;
    /** how far an arrow may slide along the route to find even ground, tried in this order */
    private static final double[] SHIFTS = {0.0, 0.4, -0.4};
    /**
     * 2026-12-02 (Robb: "wenns ne art treppe is, oder slab, dann lass uns die evt auch in ner art winkel aufstellen"):
     * where the ground under an arrow steps, the arrow lies on the slope instead of bridging it flat: the slope is
     * read this far before and after its middle, and it is never steeper than {@link #TILT_MAX}.
     */
    private static final double TILT_REACH = 0.5;
    private static final double TILT_MAX = Math.toRadians(45.0);
    /** the most a tilted arrow may hover over the ground under a part of it (the inner corner of a stair) */
    private static final double HOVER_MAX = 0.6;
    /** a flight of steps is read every this many blocks, two before and two after the arrow's middle */
    private static final double FLIGHT_STEP = 0.5;
    /** the most an arrow on a flight may hover over a step's inner corner */
    private static final double FLIGHT_HOVER = 1.05;
    /** the arrow's outline in its own frame {across, forward}: the tip, both arm ends, both arm middles */
    private static final double[][] OUTLINE = {
            {0.0, 0.20}, {-0.30, -0.18}, {0.30, -0.18}, {-0.15, 0.01}, {0.15, 0.01}};

    private static final Map<UUID, Crumbs> CRUMBS = new HashMap<>();

    private GroundArrows() {
    }

    /**
     * Keeps this player's arrows on {@code route} just ahead of where they are on it.
     *
     * @param key   names the route; arrows are laid out anew when it changes
     * @param route the way in walking order as {x, z} points (heights are read from the ground near the player)
     * @param along how far along the route the player is, in blocks from its first point
     * @param pulse a counter that goes up by one per call: one arrow swells at a time, rolling away from the player
     * @return true when at least one arrow lies on the ground
     */
    public static boolean lead(Plugin plugin, Player player, String key, List<double[]> route, double along, int pulse) {
        if (player == null || route == null || route.size() < 2) {
            clear(player);
            return false;
        }
        double[] cumulative = new double[route.size()];
        for (int i = 1; i < route.size(); i++) {
            cumulative[i] = cumulative[i - 1] + Math.hypot(route.get(i)[0] - route.get(i - 1)[0],
                    route.get(i)[1] - route.get(i - 1)[1]);
        }
        double length = cumulative[route.size() - 1];
        long firstSlot = (long) Math.ceil((along + LEAD) / GAP);
        double maxS = length - END_MARGIN;
        Crumbs set = CRUMBS.computeIfAbsent(player.getUniqueId(), id -> new Crumbs());
        World world = player.getWorld();
        if (!set.placedFor(key, firstSlot, world)) {
            set.key = key;
            set.firstSlot = firstSlot;
            // a rider sits a block over the ground their mount walks on
            double near = player.getVehicle() != null ? player.getVehicle().getLocation().getY() : player.getLocation().getY();
            for (int i = 0; i < COUNT; i++) {
                double s = (firstSlot + i) * GAP;
                if (s > maxS) {
                    set.clear(i);
                    continue;
                }
                // the arrow's own spot first, then a little before or after it on the route: the first one where
                // the whole arrow lies on even, open ground wins; a step under it is bridged, a wall skips it
                Spot best = null;
                for (double shift : SHIFTS) {
                    double at = s + shift;
                    if (at < 0 || at > maxS + 0.5) {
                        continue;
                    }
                    Spot spot = spot(world, route, cumulative, at, near);
                    if (spot != null && (best == null || spot.score() < best.score())) {
                        best = spot;
                    }
                    if (best != null && best.score() == 0) {
                        break;
                    }
                }
                if (best == null) {
                    set.clear(i);
                    continue;
                }
                near = best.ground;
                Location point = new Location(world, best.x, best.top + LIFT, best.z);
                set.place(plugin, player, i, point, best.heading, best.pitch);
            }
        }
        int active = Math.floorMod(pulse, COUNT + 2);
        int previous = Math.floorMod(pulse - 1, COUNT + 2);
        set.pulse(previous, 1.0f);
        set.pulse(active, PULSE_SCALE);
        return set.any();
    }

    /** The key of the route this player's arrows show now, or null when none are out. */
    public static String current(Player player) {
        Crumbs set = player == null ? null : CRUMBS.get(player.getUniqueId());
        return set == null || !set.any() ? null : set.key;
    }

    /** Takes this player's arrows away. */
    public static void clear(Player player) {
        if (player == null) {
            return;
        }
        Crumbs set = CRUMBS.remove(player.getUniqueId());
        if (set != null) {
            set.removeAll();
        }
    }

    /** Takes every arrow away (plugin shutdown). */
    public static void clearAll() {
        for (Crumbs set : CRUMBS.values()) {
            set.removeAll();
        }
        CRUMBS.clear();
    }

    private static int segmentAt(double[] cumulative, double s) {
        for (int i = 0; i < cumulative.length - 2; i++) {
            if (s <= cumulative[i + 1]) {
                return i;
            }
        }
        return cumulative.length - 2;
    }

    /** Radians for {@code Matrix4f.rotateY}: local +Z turned onto the walking direction. */
    private static float heading(List<double[]> route, int seg) {
        for (int j = seg; j < route.size() - 1; j++) {
            double dx = route.get(j + 1)[0] - route.get(j)[0];
            double dz = route.get(j + 1)[1] - route.get(j)[1];
            if (dx * dx + dz * dz > 1.0e-4) {
                return (float) Math.atan2(dx, dz);
            }
        }
        return 0f;
    }

    /**
     * Where an arrow at {@code s} along the route lies: the ground under its middle, the height that clears the
     * ground under its whole outline (tip, arm ends, arm middles, at the pulse's size) and how clean that is (0: even
     * and open; 1: a plant or snow over the middle; 2: a step of up to half a block bridged). Null when the middle
     * has no ground or a part of the arrow would sink more than half a block into the ground (a wall, a stair edge).
     */
    private static Spot spot(World world, List<double[]> route, double[] cumulative, double s, double near) {
        int seg = segmentAt(cumulative, s);
        double[] a = route.get(seg);
        double[] b = route.get(seg + 1);
        double span = cumulative[seg + 1] - cumulative[seg];
        double t = span < 1.0e-6 ? 0.0 : Math.max(0.0, Math.min(1.0, (s - cumulative[seg]) / span));
        double x = a[0] + (b[0] - a[0]) * t;
        double z = a[1] + (b[1] - a[1]) * t;
        double ground = groundTop(world, x, z, near);
        if (Double.isNaN(ground)) {
            return null;
        }
        float heading = heading(route, seg);
        double fx = Math.sin(heading);
        double fz = Math.cos(heading);
        double top = ground;
        double[] there = new double[OUTLINE.length];
        boolean steps = false;
        for (int k = 0; k < OUTLINE.length; k++) {
            double[] o = OUTLINE[k];
            double ox = x + o[0] * fz * PULSE_SCALE + o[1] * fx * PULSE_SCALE;
            double oz = z - o[0] * fx * PULSE_SCALE + o[1] * fz * PULSE_SCALE;
            there[k] = groundTop(world, ox, oz, ground);
            if (Double.isNaN(there[k])) {
                return null;
            }
            steps |= Math.abs(there[k] - ground) > 0.07;
            top = Math.max(top, there[k]);
        }
        Spot flight = staircase(world, x, z, ground, heading, fx, fz, there);
        if (flight != null) {
            return flight;
        }
        if (steps) {
            Spot tilted = tilted(world, x, z, ground, heading, fx, fz, there);
            if (tilted != null) {
                return tilted;
            }
        }
        if (top - ground > STEP_MAX) {
            return null;
        }
        int score = top - ground > 0.07 ? 2 : covered(world, x, z, ground) ? 1 : 0;
        return new Spot(x, z, ground, top, heading, 0f, score);
    }

    /**
     * The arrow laid on the slope of a stair or a slab step: the slope from the ground {@link #TILT_REACH} before and
     * after the middle, the arrow's middle as high as the slope needs to clear the ground under its whole outline.
     * Null when there is no clean slope (a wall, a single step the arrow does not cross, a drop).
     */
    private static Spot tilted(World world, double x, double z, double ground, float heading, double fx, double fz,
                               double[] there) {
        double back = groundTop(world, x - fx * TILT_REACH, z - fz * TILT_REACH, ground);
        double ahead = groundTop(world, x + fx * TILT_REACH, z + fz * TILT_REACH, ground);
        if (Double.isNaN(back) || Double.isNaN(ahead)) {
            return null;
        }
        double rise = ahead - back;
        if (Math.abs(rise) < 0.2 || Math.abs(rise) > 1.01) {
            return null;
        }
        double pitch = Math.max(-TILT_MAX, Math.min(TILT_MAX, Math.atan2(rise, 2 * TILT_REACH)));
        double slope = Math.tan(pitch);
        double base = Double.NEGATIVE_INFINITY;
        for (int k = 0; k < OUTLINE.length; k++) {
            base = Math.max(base, there[k] - OUTLINE[k][1] * PULSE_SCALE * slope);
        }
        for (int k = 0; k < OUTLINE.length; k++) {
            if (base + OUTLINE[k][1] * PULSE_SCALE * slope - there[k] > HOVER_MAX) {
                return null;
            }
        }
        return new Spot(x, z, ground, base, heading, (float) pitch, 0);
    }

    /**
     * The arrow laid on a flight of steps, whatever they are built of: stair blocks, slabs or full blocks (Robb,
     * 2026-12-02 night, the hub's granite steps: "pfeile, immernoch nich schräg"). The ground is read every half block
     * from one block behind the middle to one block ahead of it; it is a flight when it climbs (or falls) all the way,
     * by at most a block at a time and by one and a half to two blocks in all. A lone ledge or a wall is not a flight.
     * The arrow lies on the line through the steps' edges and may hover up to a block over a step's inner corner.
     */
    private static Spot staircase(World world, double x, double z, double ground, float heading, double fx, double fz,
                                  double[] there) {
        double[] h = new double[5];
        for (int i = 0; i < h.length; i++) {
            double d = (i - 2) * FLIGHT_STEP;
            h[i] = i == 2 ? ground : groundTop(world, x + fx * d, z + fz * d, ground);
            if (Double.isNaN(h[i])) {
                return null;
            }
        }
        double rise = h[4] - h[0];
        if (Math.abs(rise) < 1.5 || Math.abs(rise) > 2.05) {
            return null;
        }
        double sign = Math.signum(rise);
        for (int i = 0; i < h.length - 1; i++) {
            double up = (h[i + 1] - h[i]) * sign;
            if (up < -0.01 || up > 1.01) {
                return null;
            }
        }
        double pitch = Math.max(-TILT_MAX, Math.min(TILT_MAX, Math.atan2(rise, 4 * FLIGHT_STEP)));
        double slope = Math.tan(pitch);
        double base = Double.NEGATIVE_INFINITY;
        for (int k = 0; k < OUTLINE.length; k++) {
            base = Math.max(base, there[k] - OUTLINE[k][1] * PULSE_SCALE * slope);
        }
        for (int k = 0; k < OUTLINE.length; k++) {
            if (base + OUTLINE[k][1] * PULSE_SCALE * slope - there[k] > FLIGHT_HOVER) {
                return null;
            }
        }
        return new Spot(x, z, ground, base, heading, (float) pitch, 0);
    }

    /** a plant, snow or the like stands on the ground at (x, z): an arrow there would lie under it */
    private static boolean covered(World world, double x, double z, double ground) {
        Block over = world.getBlockAt((int) Math.floor(x), (int) Math.floor(ground + 0.01), (int) Math.floor(z));
        return !over.getType().isAir() && over.isPassable() && !over.isLiquid();
    }

    private record Spot(double x, double z, double ground, double top, float heading, float pitch, int score) {
    }

    /**
     * The top of the walkable ground at (x, z) nearest to height {@code near}: steps, slabs, paths and bridge decks
     * count, plants do not. NaN when the chunk is not loaded or nothing is there.
     */
    private static double groundTop(World world, double x, double z, double near) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        if (!world.isChunkLoaded(bx >> 4, bz >> 4)) {
            return Double.NaN;
        }
        int start = (int) Math.floor(near) + 3;
        for (int y = start; y >= start - 9; y--) {
            Block below = world.getBlockAt(bx, y - 1, bz);
            if (below.isPassable() || below.isLiquid()) {
                continue;
            }
            if (!world.getBlockAt(bx, y, bz).isPassable()) {
                continue;
            }
            double top = topAt(below, x, z);
            return top > below.getY() ? top : y;
        }
        return Double.NaN;
    }

    /**
     * The top of {@code block} right at (x, z). A stair's bounding box is the whole block, so the box alone reads a
     * staircase as full-block steps and the arrow could never lie on its slope (Robb, 2026-12-02 night: "die pfeile
     * sind nicht schräg auf treppen"); its collision boxes give the half step under the point. The bounding box when
     * no collision box is under the point (a fence's gap, a thin block).
     */
    private static double topAt(Block block, double x, double z) {
        double lx = x - block.getX();
        double lz = z - block.getZ();
        double top = Double.NaN;
        for (BoundingBox box : block.getCollisionShape().getBoundingBoxes()) {
            if (lx >= box.getMinX() - 1.0e-6 && lx <= box.getMaxX() + 1.0e-6
                    && lz >= box.getMinZ() - 1.0e-6 && lz <= box.getMaxZ() + 1.0e-6) {
                top = Double.isNaN(top) ? box.getMaxY() : Math.max(top, box.getMaxY());
            }
        }
        return Double.isNaN(top) ? block.getBoundingBox().getMaxY() : block.getY() + top;
    }

    /** One arm of a flat chevron pointing along {@code heading}: matrix only, no decomposition. */
    private static Matrix4f armMatrix(float heading, float pitch, int side, float scale) {
        float sweep = (float) Math.PI + side * ARM_SPREAD;
        return new Matrix4f()
                .rotateY(heading)
                .rotateX(-pitch)
                .scale(scale, 1.0f, scale)
                .translate(0.0f, 0.0f, TIP_Z)
                .rotateY(sweep)
                .translate(-ARM_W * 0.5f, 0.0f, 0.0f)
                .scale(ARM_W, ARM_H, ARM_L);
    }

    /** One player's pool: {@code COUNT} pairs of arm displays. */
    private static final class Crumbs {
        private final BlockDisplay[][] arms = new BlockDisplay[COUNT][];
        private final float[] headings = new float[COUNT];
        private final float[] pitches = new float[COUNT];
        private String key;
        private long firstSlot = Long.MIN_VALUE;

        boolean placedFor(String wanted, long slot, World world) {
            if (slot != firstSlot || wanted == null || !wanted.equals(key)) {
                return false;
            }
            for (BlockDisplay[] pair : arms) {
                if (pair != null && (pair[0] == null || !pair[0].isValid() || pair[1] == null || !pair[1].isValid()
                        || pair[0].getWorld() != world)) {
                    return false;
                }
            }
            return true;
        }

        boolean has(int i) {
            BlockDisplay[] pair = arms[i];
            return pair != null && pair[0] != null && pair[0].isValid();
        }

        boolean any() {
            for (int i = 0; i < COUNT; i++) {
                if (has(i)) {
                    return true;
                }
            }
            return false;
        }

        void place(Plugin plugin, Player viewer, int i, Location at, float heading, float pitch) {
            headings[i] = heading;
            pitches[i] = pitch;
            BlockDisplay[] pair = arms[i];
            if (pair == null || pair[0] == null || !pair[0].isValid() || pair[1] == null || !pair[1].isValid()
                    || pair[0].getWorld() != at.getWorld()) {
                clear(i);
                arms[i] = new BlockDisplay[] {spawnArm(plugin, viewer, at, heading, pitch, -1), spawnArm(plugin, viewer, at, heading, pitch, 1)};
                return;
            }
            for (int side = 0; side < 2; side++) {
                BlockDisplay arm = pair[side];
                arm.teleport(at);
                arm.setInterpolationDuration(0);
                arm.setTransformationMatrix(armMatrix(heading, pitch, side == 0 ? -1 : 1, 1.0f));
            }
        }

        void pulse(int i, float scale) {
            if (i < 0 || i >= COUNT || !has(i)) {
                return;
            }
            BlockDisplay[] pair = arms[i];
            for (int side = 0; side < 2; side++) {
                BlockDisplay arm = pair[side];
                if (arm == null || !arm.isValid()) {
                    continue;
                }
                arm.setInterpolationDelay(0);
                arm.setInterpolationDuration(PULSE_TICKS);
                arm.setTransformationMatrix(armMatrix(headings[i], pitches[i], side == 0 ? -1 : 1, scale));
            }
        }

        void clear(int i) {
            BlockDisplay[] pair = arms[i];
            if (pair != null) {
                for (BlockDisplay arm : pair) {
                    if (arm != null && arm.isValid()) {
                        arm.remove();
                    }
                }
            }
            arms[i] = null;
        }

        void removeAll() {
            for (int i = 0; i < COUNT; i++) {
                clear(i);
            }
        }

        private static BlockDisplay spawnArm(Plugin plugin, Player viewer, Location at, float heading, float pitch,
                                             int side) {
            World world = at.getWorld();
            if (world == null) {
                return null;
            }
            BlockDisplay arm = world.spawn(at, BlockDisplay.class, display -> {
                display.setPersistent(false);
                display.setVisibleByDefault(false);
                display.setInvulnerable(true);
                display.setGravity(false);
                display.setBlock(PAINT);
                display.setBrightness(new Display.Brightness(12, 15));
                display.setShadowRadius(0f);
                display.setTransformationMatrix(armMatrix(heading, pitch, side, 1.0f));
                display.addScoreboardTag(TAG);
            });
            viewer.showEntity(plugin, arm);
            return arm;
        }
    }
}
