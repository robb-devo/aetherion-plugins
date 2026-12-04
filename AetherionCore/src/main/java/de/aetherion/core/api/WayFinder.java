package de.aetherion.core.api;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.TrapDoor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * A walking route over the ground from one spot to another, for the ground arrows ({@link GroundArrows}).
 *
 * <p>Robb 2026-12-04: "Pfeile bitte immer, sehr clean machen. die aktuellen, sind 1 straight linie, auch durch sachen
 * durch." A hint's arrows used to lie on the straight line to their target, through houses and off cliffs. This finds
 * the way a player would walk: round walls and fences, up and down steps, and along a road where there is one (built
 * ground is cheaper than grass or bare rock, and the middle of a road is cheaper than its edge).
 *
 * <p>It is an A* over the standable blocks, with a budget: when the target is far or behind unloaded ground the
 * search ends early and the way leads to the spot it reached that is nearest to the target ({@link Way#complete()}
 * false). The arrows only ever lie on the next few blocks, so a way that is right for the next stretch is enough; the
 * caller asks again when the player comes to its end. The corners of the block path are pulled straight and rounded.
 *
 * <p>Main thread only (it reads blocks). It never loads a chunk.
 */
public final class WayFinder {

    /** How many blocks one search looks at. About 2 ms on loaded ground. */
    public static final int DEFAULT_BUDGET = 7000;

    private static final double ROAD = 1.0;
    private static final double WILD = 1.7;
    private static final double ROUGH = 4.0;
    private static final double EDGE = 0.22;
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    /**
     * @param points   the way in walking order as {x, z} (block middles, corners rounded), at least two points
     * @param complete it reaches the target; false: it ends at the nearest spot the search reached
     * @param length   its length in blocks
     */
    public record Way(List<double[]> points, boolean complete, double length) {

        /** How far along the way the spot nearest to (x, z) is. */
        public double along(double x, double z) {
            return project(x, z)[0];
        }

        /** How far (x, z) is from the way. */
        public double off(double x, double z) {
            return project(x, z)[1];
        }

        private double[] project(double x, double z) {
            double best = Double.MAX_VALUE;
            double at = 0.0;
            double run = 0.0;
            for (int i = 0; i < points.size() - 1; i++) {
                double[] a = points.get(i);
                double[] b = points.get(i + 1);
                double dx = b[0] - a[0];
                double dz = b[1] - a[1];
                double len = Math.hypot(dx, dz);
                double t = len < 1.0e-6 ? 0.0 : Math.max(0.0, Math.min(1.0, ((x - a[0]) * dx + (z - a[1]) * dz) / (len * len)));
                double d = Math.hypot(x - (a[0] + dx * t), z - (a[1] + dz * t));
                if (d < best - 1.0e-9) {
                    best = d;
                    at = run + len * t;
                }
                run += len;
            }
            return new double[] {at, best};
        }
    }

    private static final class Node {
        final int x;
        final int f;
        final int z;
        double g;
        double h;
        Node parent;
        boolean closed;

        Node(int x, int f, int z) {
            this.x = x;
            this.f = f;
            this.z = z;
        }
    }

    private final World world;
    private final Map<Long, Byte> kinds = new HashMap<>();
    private final Map<Long, Boolean> loaded = new HashMap<>();

    private WayFinder(World world) {
        this.world = world;
    }

    /** The way from {@code from} to {@code to} (same world), or null when {@code from} has no ground to stand on. */
    public static Way find(Location from, Location to) {
        return find(from, to, DEFAULT_BUDGET);
    }

    public static Way find(Location from, Location to, int budget) {
        if (from == null || to == null || from.getWorld() == null || !from.getWorld().equals(to.getWorld())) {
            return null;
        }
        return new WayFinder(from.getWorld()).search(from, to, Math.max(200, budget));
    }

    private Way search(Location from, Location to, int budget) {
        int[] start = ground(from);
        if (start == null) {
            return null;
        }
        int[] goal = ground(to);
        int tx = goal != null ? goal[0] : to.getBlockX();
        int tf = goal != null ? goal[1] : (int) Math.floor(to.getY() - 0.2);
        int tz = goal != null ? goal[2] : to.getBlockZ();
        Map<Long, Node> nodes = new HashMap<>();
        PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> Double.compare(a.g + a.h, b.g + b.h));
        Node first = new Node(start[0], start[1], start[2]);
        first.h = heuristic(first, tx, tf, tz);
        nodes.put(key(first.x, first.f, first.z), first);
        open.add(first);
        Node best = first;
        Node reached = null;
        int looked = 0;
        while (!open.isEmpty() && looked < budget) {
            Node node = open.poll();
            if (node.closed) {
                continue;
            }
            node.closed = true;
            looked++;
            if (node.h < best.h) {
                best = node;
            }
            if (Math.abs(node.x - tx) <= 1 && Math.abs(node.z - tz) <= 1 && Math.abs(node.f - tf) <= 2) {
                reached = node;
                break;
            }
            for (int d = 0; d < DIRS.length; d++) {
                int nx = node.x + DIRS[d][0];
                int nz = node.z + DIRS[d][1];
                boolean diagonal = d >= 4;
                int nf = Integer.MIN_VALUE;
                double extra = 0.0;
                if (diagonal) {
                    // only on the level, and never round a corner
                    if (kind(nx, node.f, nz) >= 0 && kind(node.x + DIRS[d][0], node.f, node.z) >= 0
                            && kind(node.x, node.f, node.z + DIRS[d][1]) >= 0) {
                        nf = node.f;
                    }
                } else if (kind(nx, node.f, nz) >= 0) {
                    nf = node.f;
                } else if (kind(nx, node.f + 1, nz) >= 0 && open(node.x, node.f + 3, node.z)) {
                    nf = node.f + 1;
                    extra = 0.6;
                } else {
                    for (int down = 1; down <= 3; down++) {
                        if (!open(nx, node.f - down + 1, nz)) {
                            break;
                        }
                        if (kind(nx, node.f - down, nz) >= 0 && open(nx, node.f + 1, nz) && open(nx, node.f + 2, nz)) {
                            nf = node.f - down;
                            extra = 0.4 * down;
                            break;
                        }
                    }
                }
                if (nf == Integer.MIN_VALUE) {
                    continue;
                }
                int kind = kind(nx, nf, nz);
                double cost = (diagonal ? 1.41421356 : 1.0) * (kind == 0 ? ROAD : kind == 1 ? WILD : ROUGH) + extra
                        + edges(nx, nf, nz, kind) * EDGE;
                long k = key(nx, nf, nz);
                Node next = nodes.get(k);
                if (next == null) {
                    next = new Node(nx, nf, nz);
                    next.g = Double.MAX_VALUE;
                    next.h = heuristic(next, tx, tf, tz);
                    nodes.put(k, next);
                }
                if (next.closed || node.g + cost >= next.g) {
                    continue;
                }
                next.g = node.g + cost;
                next.parent = node;
                open.add(next);
            }
        }
        Node end = reached != null ? reached : best;
        List<Node> path = new ArrayList<>();
        for (Node n = end; n != null; n = n.parent) {
            path.add(n);
        }
        Collections.reverse(path);
        if (path.size() < 2) {
            return null;
        }
        List<double[]> points = round(pull(path));
        if (reached != null) {
            // the last stretch goes to the target itself, not to the block beside it
            double[] last = points.get(points.size() - 1);
            if (Math.hypot(last[0] - to.getX(), last[1] - to.getZ()) > 0.3) {
                points.add(new double[] {to.getX(), to.getZ()});
            }
        }
        double length = 0.0;
        for (int i = 1; i < points.size(); i++) {
            length += Math.hypot(points.get(i)[0] - points.get(i - 1)[0], points.get(i)[1] - points.get(i - 1)[1]);
        }
        return points.size() < 2 || length < 0.5 ? null : new Way(points, reached != null, length);
    }

    private static double heuristic(Node n, int tx, int tf, int tz) {
        int dx = Math.abs(n.x - tx);
        int dz = Math.abs(n.z - tz);
        return (Math.max(dx, dz) + 0.41421356 * Math.min(dx, dz)) * ROAD + Math.abs(n.f - tf) * 0.4;
    }

    /** The standable block under {@code at}: its column first, then the eight round it, a little up and down. */
    private int[] ground(Location at) {
        int x = at.getBlockX();
        int z = at.getBlockZ();
        int f = (int) Math.floor(at.getY() - 0.2);
        int[][] around = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        for (int[] o : around) {
            for (int dy : new int[] {0, -1, 1, -2, 2, -3}) {
                if (kind(x + o[0], f + dy, z + o[1]) >= 0) {
                    return new int[] {x + o[0], f + dy, z + o[1]};
                }
            }
        }
        return null;
    }

    private static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    /** How many of the four neighbours are not ground of the same sort on the same level: the edge of a road. */
    private int edges(int x, int f, int z, int kind) {
        int n = 0;
        for (int d = 0; d < 4; d++) {
            int k = kind(x + DIRS[d][0], f, z + DIRS[d][1]);
            if (k < 0 || k > kind) {
                n++;
            }
        }
        return n;
    }

    /** -1: nobody stands on block (x, f, z). 0: built ground (a road, a floor, steps). 1: grass, earth, rock. 2: rough. */
    private int kind(int x, int f, int z) {
        long k = key(x, f, z);
        Byte known = kinds.get(k);
        if (known != null) {
            return known;
        }
        byte kind = read(x, f, z);
        kinds.put(k, kind);
        return kind;
    }

    private byte read(int x, int f, int z) {
        if (f < world.getMinHeight() || f + 2 >= world.getMaxHeight() || !chunk(x, z)) {
            return -1;
        }
        Block floor = world.getBlockAt(x, f, z);
        Material type = floor.getType();
        if (type.isAir() || floor.isLiquid() || floor.isPassable()) {
            return -1;
        }
        if (Tag.FENCES.isTagged(type) || Tag.WALLS.isTagged(type) || Tag.FENCE_GATES.isTagged(type)
                || Tag.DOORS.isTagged(type) || type == Material.CACTUS || type == Material.MAGMA_BLOCK
                || type == Material.CAMPFIRE || type == Material.SOUL_CAMPFIRE || type == Material.IRON_BARS
                || type == Material.CHAIN || type.name().endsWith("_PANE") || type == Material.BARRIER) {
            return -1;
        }
        BlockData data = floor.getBlockData();
        if (data instanceof TrapDoor) {
            return -1;
        }
        if (!open(x, f + 1, z) || !open(x, f + 2, z)) {
            return -1;
        }
        if (Tag.LEAVES.isTagged(type) || type == Material.FARMLAND || type == Material.SOUL_SAND
                || type == Material.MUD || type == Material.POWDER_SNOW) {
            return 2;
        }
        if (wild(type)) {
            return 1;
        }
        return 0;
    }

    private static boolean wild(Material type) {
        return switch (type) {
            case GRASS_BLOCK, DIRT, COARSE_DIRT, ROOTED_DIRT, PODZOL, MYCELIUM, SAND, RED_SAND, STONE, DEEPSLATE, ANDESITE,
                 DIORITE, GRANITE, TUFF, CALCITE, SNOW_BLOCK, MOSS_BLOCK, CLAY, NETHERRACK, END_STONE, TERRACOTTA,
                 SANDSTONE, RED_SANDSTONE, BASALT, BLACKSTONE, DRIPSTONE_BLOCK, ICE, PACKED_ICE -> true;
            default -> type.name().endsWith("_ORE");
        };
    }

    /** A player's body passes through block (x, y, z): air, plants, an open door. Never water or lava. */
    private boolean open(int x, int y, int z) {
        if (y < world.getMinHeight() || y >= world.getMaxHeight()) {
            return false;
        }
        Block block = world.getBlockAt(x, y, z);
        Material type = block.getType();
        if (type.isAir()) {
            return true;
        }
        if (block.isLiquid()) {
            return false;
        }
        if (Tag.DOORS.isTagged(type) || Tag.FENCE_GATES.isTagged(type)) {
            return true; // a player opens it
        }
        return block.isPassable() && type != Material.COBWEB && type != Material.SWEET_BERRY_BUSH
                && type != Material.FIRE && type != Material.POWDER_SNOW;
    }

    private boolean chunk(int x, int z) {
        long k = ((long) (x >> 4) << 32) ^ ((z >> 4) & 0xFFFFFFFFL);
        Boolean known = loaded.get(k);
        if (known == null) {
            known = world.isChunkLoaded(x >> 4, z >> 4);
            loaded.put(k, known);
        }
        return known;
    }

    // ------------------------------------------------------------------ from blocks to a clean line

    /** Pulls the block path straight: a corner stays only where the straight line would leave the path's ground. */
    private List<Node> pull(List<Node> path) {
        List<Node> out = new ArrayList<>();
        int i = 0;
        out.add(path.get(0));
        while (i < path.size() - 1) {
            int far = Math.min(path.size() - 1, i + 28);
            int next = i + 1;
            for (int j = far; j > i + 1; j--) {
                if (straight(path, i, j)) {
                    next = j;
                    break;
                }
            }
            out.add(path.get(next));
            i = next;
        }
        return out;
    }

    /** The straight line from path node {@code i} to {@code j} runs over ground no worse than the path between them. */
    private boolean straight(List<Node> path, int i, int j) {
        Node a = path.get(i);
        Node b = path.get(j);
        int worst = 0;
        for (int k = i; k <= j; k++) {
            Node n = path.get(k);
            worst = Math.max(worst, kind(n.x, n.f, n.z));
            if (n.f != a.f) {
                // steps on the way: keep the path's own corners there, they follow the stair
                return false;
            }
        }
        double ax = a.x + 0.5;
        double az = a.z + 0.5;
        double dx = b.x - a.x;
        double dz = b.z - a.z;
        double len = Math.hypot(dx, dz);
        int steps = (int) Math.ceil(len / 0.4);
        for (int s = 1; s < steps; s++) {
            double t = s / (double) steps;
            double x = ax + dx * t;
            double z = az + dz * t;
            // the arrow is 0.6 wide: both of its sides must lie on the path's ground
            double ox = -dz / len * 0.3;
            double oz = dx / len * 0.3;
            for (int side = -1; side <= 1; side++) {
                int k = kind((int) Math.floor(x + ox * side), a.f, (int) Math.floor(z + oz * side));
                if (k < 0 || k > worst) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Block middles of the corners, each corner cut by a short chord so the arrows turn through it. */
    private static List<double[]> round(List<Node> corners) {
        List<double[]> pts = new ArrayList<>();
        for (Node n : corners) {
            pts.add(new double[] {n.x + 0.5, n.z + 0.5});
        }
        if (pts.size() < 3) {
            return pts;
        }
        List<double[]> out = new ArrayList<>();
        out.add(pts.get(0));
        for (int i = 1; i < pts.size() - 1; i++) {
            double[] p = pts.get(i - 1);
            double[] c = pts.get(i);
            double[] n = pts.get(i + 1);
            double in = Math.hypot(c[0] - p[0], c[1] - p[1]);
            double outLen = Math.hypot(n[0] - c[0], n[1] - c[1]);
            double cut = Math.min(1.2, Math.min(in, outLen) * 0.4);
            if (cut < 0.3) {
                out.add(c);
                continue;
            }
            out.add(new double[] {c[0] + (p[0] - c[0]) / in * cut, c[1] + (p[1] - c[1]) / in * cut});
            out.add(new double[] {c[0] + (n[0] - c[0]) / outLen * cut, c[1] + (n[1] - c[1]) / outLen * cut});
        }
        out.add(pts.get(pts.size() - 1));
        return out;
    }
}
